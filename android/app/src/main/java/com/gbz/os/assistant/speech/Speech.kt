package com.gbz.os.assistant.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class SpeechCapability(val available: Boolean, val onDevice: Boolean, val description: String)

sealed interface ListenState {
    data object Idle : ListenState
    data class Listening(val partial: String, val level: Float) : ListenState
    data object Processing : ListenState
    data class Error(val message: String) : ListenState
}

/** Speech recognition only. Interpretation and execution live in other classes. Must be used on the main thread. */
class SpeechController(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private val _state = MutableStateFlow<ListenState>(ListenState.Idle)
    val state: StateFlow<ListenState> = _state.asStateFlow()

    fun capability(): SpeechCapability {
        val onDevice = Build.VERSION.SDK_INT >= 33 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        val any = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        return when {
            onDevice -> SpeechCapability(true, true, "On-device recognition available – voice works offline.")
            any -> SpeechCapability(true, false, "Uses your device's speech service. It may send audio to the provider and may need internet.")
            else -> SpeechCapability(false, false, "No speech recognition service is available. Type commands instead.")
        }
    }

    fun start(onFinal: (String) -> Unit) {
        val cap = capability()
        if (!cap.available) { _state.value = ListenState.Error("Voice recognition isn't available on this device."); return }
        stop()
        val r = try {
            if (cap.onDevice && Build.VERSION.SDK_INT >= 33) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) {
            _state.value = ListenState.Error("Couldn't start the speech service."); return
        }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _state.value = ListenState.Listening("", 0f) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val cur = _state.value
                if (cur is ListenState.Listening) _state.value = cur.copy(level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { _state.value = ListenState.Processing }
            override fun onError(error: Int) {
                _state.value = ListenState.Error(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that. Tap the mic and try again."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "The speech service needs internet right now. You can still type commands."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The speech service is busy. Try again in a moment."
                        SpeechRecognizer.ERROR_AUDIO -> "There was a problem with the microphone."
                        else -> "Voice recognition failed. You can still type commands."
                    },
                )
                cleanup()
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                _state.value = ListenState.Idle
                cleanup()
                if (text.isNotBlank()) onFinal(text) else _state.value = ListenState.Error("I didn't catch that.")
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                val cur = _state.value
                if (cur is ListenState.Listening) _state.value = cur.copy(partial = p)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        _state.value = ListenState.Listening("", 0f)
        try { r.startListening(intent) } catch (e: Exception) {
            _state.value = ListenState.Error("Couldn't start listening."); cleanup()
        }
    }

    fun stop() {
        recognizer?.let { runCatching { it.cancel() } }
        cleanup()
        if (_state.value is ListenState.Listening || _state.value is ListenState.Processing) _state.value = ListenState.Idle
    }

    fun clearError() { if (_state.value is ListenState.Error) _state.value = ListenState.Idle }

    private fun cleanup() {
        recognizer?.let { runCatching { it.destroy() } }
        recognizer = null
    }
}

/** Text-to-speech output with graceful handling of missing engines/languages. */
class SpeechOutput(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var failed = false

    private fun ensure() {
        if (tts != null || failed) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale.getDefault())
                ready = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                if (!ready) failed = true
            } else failed = true
        }
    }

    fun speak(text: String) {
        ensure()
        if (ready) tts?.speak(text.take(400), TextToSpeech.QUEUE_FLUSH, null, "gbz")
    }

    fun stop() { tts?.stop() }
    fun shutdown() { tts?.shutdown(); tts = null; ready = false }
}
