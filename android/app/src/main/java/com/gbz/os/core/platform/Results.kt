package com.gbz.os.core.platform

/** Structured outcome of a platform operation. Never report Success unless Android accepted the call. */
sealed interface ActionResult {
    data class Success(val message: String = "") : ActionResult
    data class PermissionRequired(val permission: PermissionKind, val message: String) : ActionResult
    data class Unsupported(val message: String) : ActionResult
    data class NotFound(val message: String) : ActionResult
    data class Restricted(val message: String) : ActionResult
    data class Failed(val message: String) : ActionResult

    val isSuccess: Boolean get() = this is Success
    val text: String
        get() = when (this) {
            is Success -> message
            is PermissionRequired -> message
            is Unsupported -> message
            is NotFound -> message
            is Restricted -> message
            is Failed -> message
        }
}

enum class PermissionKind(val label: String) {
    MICROPHONE("Microphone"),
    NOTIFICATIONS("Notifications"),
    WRITE_SETTINGS("Modify system settings"),
}

enum class SettingsTarget(val label: String) {
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    DISPLAY("Display"),
    SOUND("Sound"),
    BATTERY_SAVER("Battery saver"),
    PRIVACY("Privacy"),
    LOCATION("Location"),
    AIRPLANE("Airplane mode"),
    MOBILE_NETWORK("Mobile network"),
    SYSTEM("Android settings"),
    APPS("Apps"),
}

enum class PermState { GRANTED, NOT_GRANTED, DENIED_BEFORE, NOT_REQUIRED }

/** Pure interpretation of Android permission facts so it can be unit-tested. */
object PermissionInterpreter {
    fun interpret(requiredOnThisDevice: Boolean, granted: Boolean, shouldShowRationale: Boolean): PermState = when {
        !requiredOnThisDevice -> PermState.NOT_REQUIRED
        granted -> PermState.GRANTED
        shouldShowRationale -> PermState.DENIED_BEFORE
        else -> PermState.NOT_GRANTED
    }

    fun describe(state: PermState): String = when (state) {
        PermState.GRANTED -> "Granted"
        PermState.NOT_GRANTED -> "Not granted"
        PermState.DENIED_BEFORE -> "Denied – you can allow it again"
        PermState.NOT_REQUIRED -> "Not required on this Android version"
    }
}
