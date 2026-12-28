package com.gbz.os.assistant.commands

import com.gbz.os.core.platform.PermissionKind
import com.gbz.os.core.platform.SettingsTarget

/** Output of the intent classifier. Pure data – no Android types besides simple enums. */
sealed interface GbzCommand {
    data class OpenApp(val query: String) : GbzCommand
    data class OpenPackage(val packageName: String, val label: String) : GbzCommand
    data class SearchApps(val query: String) : GbzCommand
    data object ShowApps : GbzCommand
    data object ShowFavorites : GbzCommand
    data object LastApp : GbzCommand
    data object Battery : GbzCommand
    data object Storage : GbzCommand
    data object Memory : GbzCommand
    data object DeviceDetails : GbzCommand
    data object AndroidVersion : GbzCommand
    data object ScreenSize : GbzCommand
    data object Time : GbzCommand
    data object Date : GbzCommand
    data object ShowReminders : GbzCommand
    data object RecentActivity : GbzCommand
    data object Help : GbzCommand
    data object StopFocus : GbzCommand
    data class OpenSettings(val target: SettingsTarget) : GbzCommand
    data class Flashlight(val on: Boolean) : GbzCommand
    data class AddReminder(val title: String, val triggerAt: Long?) : GbzCommand
    data class DeleteReminder(val query: String) : GbzCommand
    data class DeleteReminderById(val id: Long, val title: String) : GbzCommand
    data class SaveNote(val text: String) : GbzCommand
    data class SearchNotes(val query: String) : GbzCommand
    data class ChangeTheme(val themeId: String) : GbzCommand
    data class Navigate(val route: String, val label: String) : GbzCommand
    data class StartFocus(val minutes: Int?) : GbzCommand
    data class Clarify(val message: String, val options: List<Choice>) : GbzCommand
    data class Unknown(val text: String) : GbzCommand
}

data class Choice(val label: String, val command: GbzCommand)

/** Every command returns one of these. A Success is only produced when the action really happened. */
sealed interface CommandResult {
    val message: String
    val status: String

    data class Success(override val message: String, val route: String? = null, val choices: List<Choice> = emptyList()) : CommandResult {
        override val status get() = "success"
    }
    data class PermissionRequired(override val message: String, val permission: PermissionKind) : CommandResult {
        override val status get() = "permission"
    }
    data class Unsupported(override val message: String) : CommandResult {
        override val status get() = "unsupported"
    }
    data class AppNotFound(override val message: String) : CommandResult {
        override val status get() = "not_found"
    }
    data class Ambiguous(override val message: String, val choices: List<Choice>) : CommandResult {
        override val status get() = "ambiguous"
    }
    data class DeviceRestriction(override val message: String) : CommandResult {
        override val status get() = "restricted"
    }
    data class Failed(override val message: String) : CommandResult {
        override val status get() = "failed"
    }
    data class NeedsConfirmation(override val message: String, val command: GbzCommand) : CommandResult {
        override val status get() = "confirm"
    }
}
