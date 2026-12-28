package com.gbz.os.assistant.commands

data class CommandDoc(val category: String, val example: String, val description: String)

/** Single source of truth for the documented command set: used by Help, search suggestions and docs. */
object CommandCatalog {
    val all: List<CommandDoc> = listOf(
        CommandDoc("Applications", "Open YouTube", "Opens an installed app by name or alias (YT, WhatsApp, camera, phone…)"),
        CommandDoc("Applications", "Search apps maps", "Lists installed apps that match"),
        CommandDoc("Applications", "Show installed applications", "Opens the app drawer"),
        CommandDoc("Applications", "Show favorites", "Lists your favorite apps"),
        CommandDoc("Applications", "Open last app", "Reopens the last app launched through GBZ OS"),
        CommandDoc("Device", "Show battery", "Battery level, charging state, temperature, health"),
        CommandDoc("Device", "Show storage", "Internal storage used / free"),
        CommandDoc("Device", "Show memory", "System-wide memory reported by Android"),
        CommandDoc("Device", "Android version", "Android release and SDK level"),
        CommandDoc("Device", "Show device details", "Brand, model, build and screen"),
        CommandDoc("Device", "Screen size", "Display resolution and density"),
        CommandDoc("Device", "Tell me the time", "Current time"),
        CommandDoc("Device", "Show today's date", "Current date"),
        CommandDoc("Device", "Turn on flashlight", "Switches the camera torch if the hardware allows"),
        CommandDoc("System settings", "Open Wi-Fi settings", "Opens the Android Wi-Fi page (apps cannot toggle Wi-Fi)"),
        CommandDoc("System settings", "Open Bluetooth settings", "Opens the Android Bluetooth page"),
        CommandDoc("System settings", "Open display settings", "Brightness and display"),
        CommandDoc("System settings", "Open sound settings", "Volume and sound"),
        CommandDoc("System settings", "Open battery settings", "Battery saver"),
        CommandDoc("System settings", "Open privacy settings", "Android privacy and permissions"),
        CommandDoc("System settings", "Open settings", "Android settings"),
        CommandDoc("Productivity", "Remind me to call Ali in 30 minutes", "Creates a local reminder (also: tomorrow, at 5 pm)"),
        CommandDoc("Productivity", "Show my reminders", "Lists upcoming reminders"),
        CommandDoc("Productivity", "Delete reminder call Ali", "Deletes a reminder after confirmation"),
        CommandDoc("Productivity", "Save note buy milk", "Saves a local note"),
        CommandDoc("Productivity", "Search notes milk", "Searches your notes"),
        CommandDoc("Productivity", "Start focus 25 minutes", "Starts the GBZ focus timer"),
        CommandDoc("Productivity", "Show recent activity", "Your latest GBZ AI commands"),
        CommandDoc("GBZ", "Change theme to emerald", "Applies a built-in theme"),
        CommandDoc("GBZ", "Open theme studio", "Personalization → Appearance"),
        CommandDoc("GBZ", "Change clock style", "Personalization → Clock"),
        CommandDoc("GBZ", "Open gesture settings", "Personalization → Gestures"),
        CommandDoc("GBZ", "Open wallpaper settings", "Personalization → Wallpaper"),
        CommandDoc("GBZ", "Open GBZ settings", "Personalization"),
    )

    val helpText: String = buildString {
        append("I'm an offline command assistant (not a chat model). Try:\n")
        all.groupBy { it.category }.forEach { (cat, docs) ->
            append("\n").append(cat).append(":\n")
            docs.take(4).forEach { append("  • ").append(it.example).append("\n") }
        }
        append("\nOpen Search → Commands for the complete list.")
    }
}
