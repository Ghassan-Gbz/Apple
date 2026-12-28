package com.gbz.os.assistant.commands

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import com.gbz.os.core.database.AssistantHistoryDao
import com.gbz.os.core.datastore.K
import com.gbz.os.core.datastore.SettingsRepository
import com.gbz.os.core.navigation.Routes
import com.gbz.os.core.platform.*
import com.gbz.os.core.designsystem.GbzThemes
import com.gbz.os.launcher.shortcuts.ShortcutRepository
import com.gbz.os.productivity.FocusController
import com.gbz.os.productivity.notes.NoteRepository
import com.gbz.os.productivity.reminders.ReminderRepository
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Decides whether a command needs a permission that is currently missing (permission evaluation stage). */
class PermissionEvaluator(private val context: Context) {
    fun missingFor(cmd: GbzCommand): PermissionKind? = when (cmd) {
        is GbzCommand.AddReminder, is GbzCommand.StartFocus ->
            if (!NotificationHelper.canNotify(context)) PermissionKind.NOTIFICATIONS else null
        else -> null
    }
}

/** Execution + result generation. Interpretation lives in [CommandParser]; speech lives elsewhere. */
class CommandExecutor(
    private val context: Context,
    private val apps: AppRepository,
    private val shortcuts: ShortcutRepository,
    private val system: SystemActions,
    private val device: DeviceInfoProvider,
    private val settings: SettingsRepository,
    private val notes: NoteRepository,
    private val reminders: ReminderRepository,
    private val focus: FocusController,
    private val history: AssistantHistoryDao,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val evaluator = PermissionEvaluator(context)

    suspend fun execute(cmd: GbzCommand, confirmed: Boolean = false): CommandResult {
        val missing = evaluator.missingFor(cmd)
        val result = try {
            run(cmd, confirmed)
        } catch (e: Exception) {
            CommandResult.Failed("Something went wrong while running that command.")
        }
        return if (missing != null && result is CommandResult.Success) {
            CommandResult.PermissionRequired(
                result.message + "\nHowever, notifications are blocked for GBZ OS, so it can't alert you. Allow notifications in the Privacy center.",
                missing,
            )
        } else result
    }

    private fun fromAction(r: ActionResult, ok: String): CommandResult = when (r) {
        is ActionResult.Success -> CommandResult.Success(r.message.ifBlank { ok })
        is ActionResult.PermissionRequired -> CommandResult.PermissionRequired(r.message, r.permission)
        is ActionResult.Unsupported -> CommandResult.Unsupported(r.message)
        is ActionResult.NotFound -> CommandResult.AppNotFound(r.message)
        is ActionResult.Restricted -> CommandResult.DeviceRestriction(r.message)
        is ActionResult.Failed -> CommandResult.Failed(r.message)
    }

    private suspend fun launch(app: AppInfo): CommandResult {
        val r = apps.launch(app)
        if (r is ActionResult.Success) shortcuts.recordLaunch(app.packageName)
        return fromAction(r, "Opening ${app.label}.")
    }

    private suspend fun openApp(query: String): CommandResult {
        val q = CommandParser.normalize(query)
        val all = apps.apps.value
        // Specials that map to the user's default handler
        val special: Intent? = when (q) {
            "camera" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            "phone", "dialer", "dial" -> Intent(Intent.ACTION_DIAL)
            "browser", "web browser" -> Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://"))
            else -> null
        }
        if (special != null) {
            val pkg = system.defaultPackageFor(special)
            val app = pkg?.let { p -> all.firstOrNull { it.packageName == p } }
            if (app != null) return launch(app)
            if (q == "camera" || q == "phone" || q == "dialer" || q == "dial") {
                val r = system.startIntent(special)
                if (r.isSuccess) return CommandResult.Success("Opening $q.")
            }
        }
        return when (val m = AppMatcher.resolve(q, all)) {
            is MatchResult.Single -> launch(m.app)
            is MatchResult.Multiple -> CommandResult.Ambiguous(
                "I found more than one app for \"$query\". Which one?",
                m.apps.map { Choice(it.label, GbzCommand.OpenPackage(it.packageName, it.label)) },
            )
            MatchResult.None -> CommandResult.AppNotFound("I couldn't find an installed app called \"$query\". Try \"search apps $query\".")
        }
    }

    private fun fmtTime(ms: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

    private suspend fun run(cmd: GbzCommand, confirmed: Boolean): CommandResult = when (cmd) {
        is GbzCommand.OpenApp -> openApp(cmd.query)
        is GbzCommand.OpenPackage -> apps.find(cmd.packageName)?.let { launch(it) }
            ?: CommandResult.AppNotFound("${cmd.label} is no longer available.")

        is GbzCommand.SearchApps -> {
            val q = CommandParser.normalize(cmd.query)
            val found = apps.apps.value.map { it to AppMatcher.score(q, it) }.filter { it.second > 0 }
                .sortedByDescending { it.second }.map { it.first }
            if (found.isEmpty()) CommandResult.AppNotFound("No installed app matches \"${cmd.query}\".")
            else CommandResult.Success(
                "Found ${found.size} app${if (found.size == 1) "" else "s"} matching \"${cmd.query}\". Tap one to open it.",
                choices = found.take(6).map { Choice(it.label, GbzCommand.OpenPackage(it.packageName, it.label)) },
            )
        }

        GbzCommand.ShowApps -> CommandResult.Success("You have ${apps.apps.value.size} launchable apps. Opening the app drawer.", route = Routes.DRAWER)
        GbzCommand.ShowFavorites -> {
            val favs = shortcuts.favoriteList().filter { it.area == ShortcutRepository.AREA_HOME }
                .mapNotNull { apps.find(it.packageName) }
            if (favs.isEmpty()) CommandResult.Success("You have no favorite apps yet. Long-press an app in the drawer and choose \"Add to favorites\".")
            else CommandResult.Success("Your favorites: ${favs.joinToString { it.label }}.", choices = favs.take(6).map { Choice(it.label, GbzCommand.OpenPackage(it.packageName, it.label)) })
        }
        GbzCommand.LastApp -> {
            val pkg = shortcuts.lastLaunchedPackage()
            val app = pkg?.let { apps.find(it) }
            if (app == null) CommandResult.AppNotFound("I haven't launched any app for you yet. (Android doesn't let launchers read other apps' usage without the Usage Access permission, which GBZ OS doesn't use.)")
            else launch(app)
        }

        GbzCommand.Battery -> device.batteryNow()?.let { b ->
            val temp = b.temperatureC?.let { String.format(Locale.US, ", %.1f °C", it) } ?: ""
            CommandResult.Success("Battery is at ${b.percent}% (${b.status.lowercase()}, ${b.source.lowercase()}$temp). Health reported by Android: ${b.health}.")
        } ?: CommandResult.Failed("Android didn't report battery information.")

        GbzCommand.Storage -> device.storage()?.let { s ->
            CommandResult.Success("Internal storage: ${Format.bytes(s.usedBytes)} used of ${Format.bytes(s.totalBytes)} (${(s.usedFraction * 100).toInt()}%), ${Format.bytes(s.freeBytes)} free." + if (s.isLow) " Space is running low." else "")
        } ?: CommandResult.Failed("Couldn't read storage information.")

        GbzCommand.Memory -> device.memory()?.let { m ->
            CommandResult.Success("Android reports ${Format.bytes(m.availableBytes)} available of ${Format.bytes(m.totalBytes)} total system memory. This is device-wide, not specific to GBZ OS." + if (m.lowMemory) " The system is currently low on memory." else "")
        } ?: CommandResult.Failed("Couldn't read memory information.")

        GbzCommand.DeviceDetails -> device.overview().let { o ->
            CommandResult.Success("${o.manufacturer.replaceFirstChar { it.uppercase() }} ${o.model} • Android ${o.androidVersion} (API ${o.sdk}) • ${o.screenWidthPx}×${o.screenHeightPx}px @ ${o.densityDpi}dpi • ${o.abi}.", route = Routes.DASHBOARD)
        }
        GbzCommand.AndroidVersion -> device.overview().let { CommandResult.Success("Android ${it.androidVersion}, API level ${it.sdk}, security patch ${it.securityPatch.ifBlank { "not reported" }}.") }
        GbzCommand.ScreenSize -> device.overview().let { CommandResult.Success("Screen: ${it.screenWidthPx}×${it.screenHeightPx} pixels at ${it.densityDpi} dpi.") }
        GbzCommand.Time -> CommandResult.Success("It's ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(clock()))}.")
        GbzCommand.Date -> CommandResult.Success("Today is ${DateFormat.getDateInstance(DateFormat.FULL).format(Date(clock()))}.")

        is GbzCommand.OpenSettings -> {
            val r = system.openSettings(cmd.target)
            val note = when (cmd.target) {
                SettingsTarget.WIFI, SettingsTarget.BLUETOOTH, SettingsTarget.AIRPLANE, SettingsTarget.MOBILE_NETWORK ->
                    " Android doesn't let apps switch this on or off directly, so you can change it there."
                else -> ""
            }
            if (r is ActionResult.Success) CommandResult.Success(r.message + note) else fromAction(r, "")
        }

        is GbzCommand.Flashlight -> when (val r = system.setTorch(cmd.on)) {
            is ActionResult.Success -> CommandResult.Success(r.message)
            else -> fromAction(r, "")
        }

        is GbzCommand.AddReminder -> addReminder(cmd)
        GbzCommand.ShowReminders -> {
            val now = clock()
            val upcoming = reminders.snapshot().filter { !it.done }
            if (upcoming.isEmpty()) CommandResult.Success("You have no upcoming reminders.", route = null)
            else CommandResult.Success(
                "Upcoming reminders:\n" + upcoming.take(5).joinToString("\n") { "• ${it.title} — ${fmtTime(it.triggerAt)}${if (it.triggerAt < now) " (overdue)" else ""}" },
                route = Routes.REMINDERS,
            )
        }
        is GbzCommand.DeleteReminder -> {
            val q = cmd.query.lowercase()
            val matches = reminders.snapshot().filter { q.isBlank() || it.title.lowercase().contains(q) }
            when {
                matches.isEmpty() -> CommandResult.Failed("I couldn't find a reminder matching \"${cmd.query}\".")
                matches.size == 1 -> {
                    val r = matches[0]
                    CommandResult.NeedsConfirmation("Delete the reminder \"${r.title}\"?", GbzCommand.DeleteReminderById(r.id, r.title))
                }
                else -> CommandResult.Ambiguous(
                    "Which reminder should I delete?",
                    matches.take(6).map { Choice(it.title, GbzCommand.DeleteReminderById(it.id, it.title)) },
                )
            }
        }
        is GbzCommand.DeleteReminderById ->
            if (!confirmed) CommandResult.NeedsConfirmation("Delete the reminder \"${cmd.title}\"?", cmd)
            else { reminders.delete(cmd.id); CommandResult.Success("Deleted the reminder \"${cmd.title}\".") }

        is GbzCommand.SaveNote ->
            if (cmd.text.isBlank()) CommandResult.Ambiguous("What should the note say? Type: save note <your text>", emptyList())
            else { notes.quickSave(cmd.text); CommandResult.Success("Saved your note.", route = null) }
        is GbzCommand.SearchNotes -> {
            val found = notes.search(cmd.query)
            if (found.isEmpty()) CommandResult.Success("No notes match \"${cmd.query}\".")
            else CommandResult.Success("Found ${found.size} note${if (found.size == 1) "" else "s"}:\n" + found.take(5).joinToString("\n") { "• ${it.title.ifBlank { it.body.take(40) }}" }, route = Routes.NOTES)
        }

        is GbzCommand.ChangeTheme -> {
            val p = GbzThemes.byId(cmd.themeId)
            settings.edit { it[K.themeId] = p.id; it[K.customHue] = -1f }
            CommandResult.Success("Theme changed to ${p.name}.")
        }
        is GbzCommand.Navigate -> CommandResult.Success("Opening ${cmd.label}.", route = cmd.route)
        is GbzCommand.StartFocus -> {
            val minutes = (cmd.minutes ?: settings.current().focusMinutes).coerceIn(1, 180)
            focus.start(minutes)
            CommandResult.Success("Focus session started for $minutes minutes. I'll notify you when it ends. (GBZ OS can't block other apps – this is a timer and session log.)", route = Routes.FOCUS)
        }
        GbzCommand.StopFocus -> { focus.cancel(); CommandResult.Success("Focus session stopped.") }
        GbzCommand.RecentActivity -> {
            val recent = history.recentUserCommands(6)
            if (recent.isEmpty()) CommandResult.Success("No recent GBZ AI activity yet.")
            else CommandResult.Success("Recent commands:\n" + recent.joinToString("\n") { "• ${it.text}" })
        }
        GbzCommand.Help -> CommandResult.Success(CommandCatalog.helpText)
        is GbzCommand.Clarify -> CommandResult.Ambiguous(cmd.message, cmd.options)
        is GbzCommand.Unknown -> {
            // A bare app name such as "youtube" is accepted only when it is an exact, unambiguous label.
            val m = AppMatcher.resolve(cmd.text, apps.apps.value)
            if (m is MatchResult.Single && m.app.label.equals(CommandParser.normalize(cmd.text), ignoreCase = true)) launch(m.app)
            else CommandResult.Unsupported("I don't understand \"${cmd.text}\" yet. I only run the supported offline commands and I don't answer general questions. Say \"help\" to see what I can do.")
        }
    }

    private suspend fun addReminder(cmd: GbzCommand.AddReminder): CommandResult {
        val now = clock()
        val at = cmd.triggerAt
        if (at == null) {
            return CommandResult.Ambiguous(
                "When should I remind you about \"${cmd.title}\"?",
                listOf(
                    Choice("In 30 minutes", GbzCommand.AddReminder(cmd.title, now + 30 * 60_000L)),
                    Choice("In 1 hour", GbzCommand.AddReminder(cmd.title, now + 60 * 60_000L)),
                    Choice("In 3 hours", GbzCommand.AddReminder(cmd.title, now + 3 * 60 * 60_000L)),
                ),
            )
        }
        if (at <= now) return CommandResult.Failed("That time has already passed. Try \"in 10 minutes\" or \"tomorrow at 9 am\".")
        val saved = reminders.add(cmd.title, at)
        return if (!saved.scheduled) CommandResult.Failed("I saved the reminder but Android would not schedule it. Open Reminders to check it.")
        else CommandResult.Success("Reminder set: \"${cmd.title}\" at ${fmtTime(at)}.", route = null)
    }
}
