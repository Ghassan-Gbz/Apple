package com.gbz.os

import android.app.Application
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import com.gbz.os.assistant.commands.CommandExecutor
import com.gbz.os.assistant.speech.SpeechController
import com.gbz.os.assistant.speech.SpeechOutput
import com.gbz.os.backup.BackupRepository
import com.gbz.os.core.database.GbzDatabase
import com.gbz.os.core.datastore.GbzSettings
import com.gbz.os.core.datastore.K
import com.gbz.os.core.datastore.SettingsRepository
import com.gbz.os.core.platform.AppRepository
import com.gbz.os.core.platform.BatteryState
import com.gbz.os.core.platform.DeviceInfoProvider
import com.gbz.os.core.platform.NotificationHelper
import com.gbz.os.core.platform.SystemActions
import com.gbz.os.launcher.shortcuts.ShortcutRepository
import com.gbz.os.productivity.FocusController
import com.gbz.os.productivity.notes.NoteRepository
import com.gbz.os.productivity.reminders.ReminderRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Manual dependency injection: one lazily-built graph shared by the whole process. */
class AppContainer(context: Context) {
    val context: Context = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val db: GbzDatabase by lazy { GbzDatabase.build(this.context) }
    val settings = SettingsRepository(this.context, appScope)
    val settingsState: StateFlow<GbzSettings?> =
        settings.settings.map<GbzSettings, GbzSettings?> { it }.stateIn(appScope, SharingStarted.Eagerly, null)

    val apps = AppRepository(this.context, appScope)
    val system: SystemActions by lazy { SystemActions(this.context) }
    val device = DeviceInfoProvider(this.context)
    val shortcuts: ShortcutRepository by lazy { ShortcutRepository(db) }
    val notes: NoteRepository by lazy { NoteRepository(db.noteDao()) }
    val reminders: ReminderRepository by lazy { ReminderRepository(this.context, db.reminderDao()) }
    val focus: FocusController by lazy { FocusController(this.context, db.focusDao(), settings) }
    val speech: SpeechController by lazy { SpeechController(this.context) }
    val speechOut: SpeechOutput by lazy { SpeechOutput(this.context) }
    val executor: CommandExecutor by lazy {
        CommandExecutor(this.context, apps, shortcuts, system, device, settings, notes, reminders, focus, db.assistantHistoryDao())
    }
    val backup: BackupRepository by lazy {
        BackupRepository(this.context, db, settings, reminders, BuildConfig.VERSION_NAME)
    }

    /** One-shot user messages (shown as snackbars) and "Home pressed" events. */
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val homeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Registered with the system only while a UI is collecting it. */
    val battery: StateFlow<BatteryState?> =
        device.batteryFlow().map<BatteryState, BatteryState?> { it }.stateIn(appScope, SharingStarted.WhileSubscribed(5_000), device.batteryNow())

    fun start() {
        NotificationHelper.createChannels(context)
        apps.start()
        appScope.launch { runCatching { seedDockOnce() } }
    }

    /** First run: pre-fill the dock with the user's default phone / messages / browser / camera apps. */
    private suspend fun seedDockOnce() {
        apps.loaded.first { it }
        if (settings.current().dockSeeded) return
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        )
        val known = apps.apps.value.map { it.packageName }.toSet()
        val pkgs = intents.mapNotNull { system.defaultPackageFor(it) }.filter { it in known }
        shortcuts.seedDock(pkgs)
        settings.set(K.dockSeeded, true)
    }
}

class GbzApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}
