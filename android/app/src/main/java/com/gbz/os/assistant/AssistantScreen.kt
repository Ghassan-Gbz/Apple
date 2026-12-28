package com.gbz.os.assistant

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gbz.os.AppContainer
import com.gbz.os.assistant.commands.*
import com.gbz.os.assistant.speech.ListenState
import com.gbz.os.assistant.speech.SpeechCapability
import com.gbz.os.core.database.AssistantHistoryEntity
import com.gbz.os.core.designsystem.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AssistantState(
    val processing: Boolean = false,
    val choices: List<Choice> = emptyList(),
    val confirm: GbzCommand? = null,
    val prompt: String? = null,
)

class AssistantViewModel(private val c: AppContainer) : ViewModel() {
    private val dao = c.db.assistantHistoryDao()
    val messages: StateFlow<List<AssistantHistoryEntity>> = dao.observeAll().catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val state = MutableStateFlow(AssistantState())
    val navEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val listen: StateFlow<ListenState> = c.speech.state
    val capability: SpeechCapability by lazy { c.speech.capability() }

    private fun run(cmd: GbzCommand, confirmed: Boolean) {
        viewModelScope.launch {
            state.value = AssistantState(processing = true)
            val result = c.executor.execute(cmd, confirmed)
            runCatching { dao.insert(AssistantHistoryEntity(role = "assistant", text = result.message, status = result.status, createdAt = System.currentTimeMillis())); dao.trim(300) }
            state.value = when (result) {
                is CommandResult.Ambiguous -> AssistantState(choices = result.choices)
                is CommandResult.Success -> AssistantState(choices = result.choices)
                is CommandResult.NeedsConfirmation -> AssistantState(confirm = result.command)
                else -> AssistantState()
            }
            if (result is CommandResult.Success && result.route != null) navEvents.tryEmit(result.route)
            if (c.settings.current().speakResponses) c.speechOut.speak(result.message)
        }
    }

    fun submit(text: String) {
        val t = text.trim()
        if (t.isEmpty() || state.value.processing) return
        viewModelScope.launch {
            runCatching { dao.insert(AssistantHistoryEntity(role = "user", text = t, status = "", createdAt = System.currentTimeMillis())) }
            run(CommandParser.parse(t), confirmed = false)
        }
    }

    fun choose(choice: Choice) {
        viewModelScope.launch {
            runCatching { dao.insert(AssistantHistoryEntity(role = "user", text = choice.label, status = "", createdAt = System.currentTimeMillis())) }
            run(choice.command, confirmed = true)
        }
    }

    fun answerConfirmation(yes: Boolean) {
        val cmd = state.value.confirm ?: return
        if (yes) run(cmd, confirmed = true) else {
            state.value = AssistantState()
            viewModelScope.launch { runCatching { dao.insert(AssistantHistoryEntity(role = "assistant", text = "Okay, I cancelled that.", status = "success", createdAt = System.currentTimeMillis())) } }
        }
    }

    fun startVoice() { c.speech.start { submit(it) } }
    fun stopVoice() { c.speech.stop() }
    fun dismissError() { c.speech.clearError() }
    fun clear() { viewModelScope.launch { runCatching { dao.clear() }; state.value = AssistantState() } }
    override fun onCleared() { c.speech.stop() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(initialCommand: String?, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val p = LocalGbz.current
    val vm = gbzViewModel { AssistantViewModel(it) }
    val context = LocalContext.current
    val messages by vm.messages.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val listen by vm.listen.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(initialCommand) { if (!initialCommand.isNullOrBlank()) vm.submit(initialCommand) }
    LaunchedEffect(Unit) { vm.navEvents.collect { onNavigate(it) } }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startVoice()
    }
    fun mic() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.startVoice()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    GbzScreen(
        title = "GBZ AI", onBack = onBack,
        actions = { IconButton(onClick = vm::clear) { Icon(Icons.Rounded.DeleteSweep, "Clear conversation", tint = p.textPrimary) } },
    ) {
        Column(Modifier.fillMaxSize()) {
            Text(
                if (vm.capability.available) vm.capability.description else vm.capability.description,
                style = MaterialTheme.typography.bodySmall, color = p.textSecondary,
                modifier = Modifier.padding(horizontal = GbzSpacing.lg),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (messages.isEmpty()) {
                    Column(Modifier.fillMaxSize().padding(GbzSpacing.xl), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        GbzLogo(72.dp)
                        Spacer(Modifier.height(GbzSpacing.md))
                        Text("How can I help?", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                        Text("Offline commands that run on your phone. I'm not a chat model.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Spacer(Modifier.height(GbzSpacing.lg))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm), verticalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
                            listOf("Show battery", "Open settings", "Turn on flashlight", "Remind me to stretch in 30 minutes", "Change theme to emerald", "Help").forEach { s ->
                                GbzChip(s, false, { vm.submit(s) })
                            }
                        }
                    }
                } else {
                    LazyColumn(state = listState, contentPadding = PaddingValues(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
                        items(messages, key = { it.id }) { m -> Bubble(m) }
                        if (state.processing) item { Text("Working on it…", color = p.textSecondary, style = MaterialTheme.typography.bodySmall) }
                        if (state.choices.isNotEmpty()) item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm), verticalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
                                state.choices.forEach { ch -> GbzChip(ch.label, false, { vm.choose(ch) }) }
                            }
                        }
                        if (state.confirm != null) item {
                            Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
                                PrimaryButton("Yes, do it", { vm.answerConfirmation(true) })
                                GhostButton("No", { vm.answerConfirmation(false) })
                            }
                        }
                    }
                }
                ListeningOverlay(listen, onCancel = vm::stopVoice, onDismissError = vm::dismissError)
            }
            Row(Modifier.fillMaxWidth().padding(GbzSpacing.md), verticalAlignment = Alignment.CenterVertically) {
                GbzTextField(
                    input, { input = it }, "Type a command…", Modifier.weight(1f), imeAction = ImeAction.Send,
                    onImeAction = { vm.submit(input); input = "" },
                )
                Spacer(Modifier.width(GbzSpacing.sm))
                IconButton(onClick = { mic() }, enabled = vm.capability.available) {
                    Icon(Icons.Rounded.Mic, "Voice input", tint = if (vm.capability.available) p.accent else p.textSecondary)
                }
                IconButton(onClick = { vm.submit(input); input = "" }) { Icon(Icons.Rounded.Send, "Send", tint = p.highlight) }
            }
        }
    }
}

@Composable
private fun Bubble(m: AssistantHistoryEntity) {
    val p = LocalGbz.current
    val user = m.role == "user"
    val tint = when (m.status) {
        "success" -> p.success
        "permission", "ambiguous", "confirm" -> p.highlight
        "" -> p.textPrimary
        else -> p.danger
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(GbzRadius.md))
                .background(if (user) p.accent.copy(alpha = 0.35f) else p.glass).padding(GbzSpacing.md),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                if (!user) {
                    Icon(
                        when (m.status) { "success" -> Icons.Rounded.CheckCircle; "permission" -> Icons.Rounded.Lock; "ambiguous", "confirm" -> Icons.Rounded.HelpOutline; else -> Icons.Rounded.ErrorOutline },
                        null, tint = tint, modifier = Modifier.size(GbzIconSize.sm).padding(top = 2.dp),
                    )
                    Spacer(Modifier.width(GbzSpacing.sm))
                }
                Text(m.text, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
            }
        }
    }
}

@Composable
private fun ListeningOverlay(state: ListenState, onCancel: () -> Unit, onDismissError: () -> Unit) {
    val p = LocalGbz.current
    val motion = LocalMotion.current
    if (state is ListenState.Idle) return
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
        GlassPanel(Modifier.padding(GbzSpacing.xl).fillMaxWidth(), highlight = true) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                when (state) {
                    is ListenState.Listening -> {
                        val pulse = if (motion.enabled) rememberInfiniteTransition(label = "pulse").animateFloat(1f, 1.18f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p").value else 1f
                        Box(Modifier.size(84.dp).scale(pulse * (1f + state.level * 0.25f)).clip(CircleShape).background(p.accent.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        Spacer(Modifier.height(GbzSpacing.md))
                        Text(state.partial.ifBlank { "Listening…" }, color = p.textPrimary, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(GbzSpacing.md))
                        GhostButton("Cancel", onCancel)
                    }
                    ListenState.Processing -> {
                        CircularProgressIndicator(color = p.accent)
                        Spacer(Modifier.height(GbzSpacing.md))
                        Text("Processing…", color = p.textPrimary)
                    }
                    is ListenState.Error -> {
                        Icon(Icons.Rounded.MicOff, null, tint = p.danger, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(GbzSpacing.sm))
                        Text(state.message, color = p.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(GbzSpacing.md))
                        GhostButton("OK", onDismissError)
                    }
                    ListenState.Idle -> Unit
                }
            }
        }
    }
}
