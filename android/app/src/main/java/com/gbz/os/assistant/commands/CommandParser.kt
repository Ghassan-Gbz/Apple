package com.gbz.os.assistant.commands

import com.gbz.os.core.navigation.Routes
import com.gbz.os.core.platform.SettingsTarget
import com.gbz.os.productivity.reminders.ReminderTime

/**
 * Offline, rule-based intent classifier. It is deliberately NOT a language model:
 * it understands the documented command set with flexible word order and tolerates small typos.
 */
object CommandParser {

    private val vocabulary = setOf(
        "battery", "bluetooth", "wifi", "flashlight", "torch", "settings", "setting", "storage", "memory",
        "reminder", "reminders", "theme", "themes", "display", "brightness", "sound", "privacy", "permissions",
        "permission", "notes", "note", "favorites", "favourites", "favorite", "applications", "application",
        "installed", "details", "android", "version", "focus", "wallpaper", "wallpapers", "gesture", "gestures",
        "search", "delete", "remove", "create", "launch", "show", "turn", "switch", "enable", "disable",
        "activate", "airplane", "location", "dashboard", "personalize", "customize", "backup", "restore",
        "history", "activity", "recent", "upcoming", "cancel", "information", "resolution", "dimensions",
        "device", "storage", "assistant", "control", "center", "centre", "studio", "launcher", "configuration",
        "pomodoro", "cellular", "mobile", "saver", "volume", "previous", "start", "remind", "please",
    )

    fun normalize(raw: String): String {
        var s = raw.lowercase().trim()
        s = s.replace("p.m.", "pm").replace("a.m.", "am").replace("wi-fi", "wifi").replace("wi fi", "wifi")
            .replace("’", "").replace("'", "")
        s = s.replace(Regex("(?<!\\d):|:(?!\\d)"), " ")
        s = s.replace(Regex("[^\\p{L}\\p{N}: ]"), " ")
        return s.replace(Regex("\\s+"), " ").trim()
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    /** Corrects a single token to a known command word when it is a close misspelling. */
    fun fix(token: String): String {
        if (token.length < 5 || token in vocabulary) return token
        val maxDist = if (token.length >= 8) 2 else 1
        var best: String? = null
        var bestDist = maxDist + 1
        for (w in vocabulary) {
            if (w[0] != token[0] || kotlin.math.abs(w.length - token.length) > maxDist) continue
            val d = levenshtein(token, w)
            if (d < bestDist) { best = w; bestDist = d }
        }
        return best ?: token
    }

    private val themeAliases = listOf(
        "minimal black" to "minimal_black", "premium light" to "premium_light", "deep space" to "deep_space",
        "cyber blue" to "cyber_blue", "neon violet" to "neon_violet", "arctic cyan" to "arctic_cyan",
        "midnight" to "midnight", "emerald" to "emerald", "crimson" to "crimson", "space" to "deep_space",
        "cyber" to "cyber_blue", "neon" to "neon_violet", "violet" to "neon_violet", "purple" to "neon_violet",
        "arctic" to "arctic_cyan", "cyan" to "arctic_cyan", "blue" to "cyber_blue", "green" to "emerald",
        "red" to "crimson", "black" to "minimal_black", "amoled" to "minimal_black", "light" to "premium_light",
        "white" to "premium_light", "dark" to "midnight",
    )

    val themeChoices: List<Pair<String, String>> = listOf(
        "Midnight" to "midnight", "Deep Space" to "deep_space", "Cyber Blue" to "cyber_blue",
        "Neon Violet" to "neon_violet", "Arctic Cyan" to "arctic_cyan", "Emerald" to "emerald",
        "Crimson" to "crimson", "Minimal Black" to "minimal_black", "Premium Light" to "premium_light",
    )

    private val openVerb = Regex(
        "^(?:please |kindly )?(?:can you |could you |would you |will you )?(?:please )?" +
            "(?:open|launch|start|run|go to|take me to|show me|switch to|bring up|fire up)\\s+(?:the |my )?(?:app |application )?(.+?)(?: app| application)?$",
    )

    fun parse(raw: String, now: Long = System.currentTimeMillis()): GbzCommand {
        val n = normalize(raw)
        if (n.isBlank()) return GbzCommand.Unknown(raw)
        val t = n.split(' ').map(::fix)
        val c = t.joinToString(" ")
        val set = t.toSet()
        val padded = " $c "
        fun has(vararg w: String) = w.any { it in set }
        fun phrase(p: String) = padded.contains(" $p ")

        // ---- help -------------------------------------------------------------------------
        if (has("help") || phrase("what can you do") || phrase("list commands") || phrase("supported commands")) return GbzCommand.Help

        // ---- reminders ---------------------------------------------------------------------
        if (has("reminder", "reminders", "remind")) {
            val delVerb = has("delete", "remove", "cancel", "clear")
            val addVerb = has("add", "create", "set", "new", "make", "remind")
            return when {
                delVerb -> GbzCommand.DeleteReminder(
                    n.replace(Regex("^.*?reminders?"), "").replace(Regex("^\\s*(called|named|about|for|to|titled)\\s+"), "").trim(),
                )
                addVerb -> ReminderTime.parse(n, now).let { GbzCommand.AddReminder(it.title, it.triggerAt) }
                else -> GbzCommand.ShowReminders
            }
        }

        // ---- notes -------------------------------------------------------------------------
        if (has("note", "notes", "memo")) {
            val argRegex = Regex("(?i)\\b(?:note|memo)s?\\b[\\s:,-]*(?:that|saying|called|titled|to say|for)?[\\s:,-]*(.*)")
            val arg = argRegex.find(raw)?.groupValues?.get(1)?.trim().orEmpty()
            return when {
                has("search", "find", "look", "lookup") -> GbzCommand.SearchNotes(arg.removePrefix("for ").trim())
                has("save", "add", "create", "write", "take", "new", "make", "jot") -> GbzCommand.SaveNote(arg)
                else -> GbzCommand.Navigate(Routes.NOTES, "Notes")
            }
        }

        // ---- flashlight --------------------------------------------------------------------
        if (has("flashlight", "torch", "flashlite") || phrase("flash light")) {
            val on = has("on", "enable", "activate", "start")
            val off = has("off", "disable", "stop", "kill")
            return when {
                on && !off -> GbzCommand.Flashlight(true)
                off && !on -> GbzCommand.Flashlight(false)
                else -> GbzCommand.Clarify(
                    "Do you want the flashlight on or off?",
                    listOf(Choice("Turn on", GbzCommand.Flashlight(true)), Choice("Turn off", GbzCommand.Flashlight(false))),
                )
            }
        }

        // ---- focus -------------------------------------------------------------------------
        if (has("focus", "pomodoro")) {
            if (has("stop", "end", "cancel")) return GbzCommand.StopFocus
            val minutes = Regex("(\\d{1,3})").find(n)?.value?.toIntOrNull()
            return GbzCommand.StartFocus(minutes)
        }

        // ---- GBZ places --------------------------------------------------------------------
        if (has("gbz") && has("settings", "setting", "configuration", "config", "preferences")) return GbzCommand.Navigate(Routes.studio(), "GBZ settings")
        if (phrase("theme studio")) return GbzCommand.Navigate(Routes.studio("appearance"), "Theme studio")
        if (phrase("clock style")) return GbzCommand.Navigate(Routes.studio("clock"), "Clock settings")
        if (phrase("launcher configuration") || has("personalize", "customize", "personalization", "customise", "personalise")) {
            return GbzCommand.Navigate(Routes.studio(), "Personalization")
        }
        if (has("wallpaper", "wallpapers")) return GbzCommand.Navigate(Routes.studio("wallpaper"), "Wallpaper settings")
        if (has("gesture", "gestures")) return GbzCommand.Navigate(Routes.studio("gestures"), "Gesture settings")
        if (phrase("control center") || phrase("control centre")) return GbzCommand.Navigate(Routes.CONTROL, "Control center")
        if (has("dashboard")) return GbzCommand.Navigate(Routes.DASHBOARD, "Device dashboard")
        if (phrase("privacy center")) return GbzCommand.Navigate(Routes.PRIVACY, "Privacy center")
        if (has("backup", "restore")) return GbzCommand.Navigate(Routes.BACKUP, "Backup & restore")

        // ---- themes ------------------------------------------------------------------------
        val themeAlias = themeAliases.firstOrNull { (alias, _) -> padded.contains(" $alias ") }
        val themeWord = has("theme", "themes")
        if (themeWord || (themeAlias != null && has("use", "switch", "change", "set", "apply"))) {
            if (themeAlias != null) return GbzCommand.ChangeTheme(themeAlias.second)
            if (has("studio", "customize", "settings")) return GbzCommand.Navigate(Routes.studio("appearance"), "Theme studio")
            return GbzCommand.Clarify(
                "Which theme would you like?",
                themeChoices.map { (label, id) -> Choice(label, GbzCommand.ChangeTheme(id)) },
            )
        }

        // ---- Android settings --------------------------------------------------------------
        val settingsWord = has("settings", "setting")
        val target: SettingsTarget? = when {
            has("wifi") -> SettingsTarget.WIFI
            has("bluetooth") -> SettingsTarget.BLUETOOTH
            has("airplane", "flight") -> SettingsTarget.AIRPLANE
            has("location", "gps") -> SettingsTarget.LOCATION
            has("display", "brightness") -> SettingsTarget.DISPLAY
            has("sound", "volume", "audio") -> SettingsTarget.SOUND
            has("privacy", "permissions", "permission") -> SettingsTarget.PRIVACY
            has("mobile", "cellular") && settingsWord -> SettingsTarget.MOBILE_NETWORK
            has("battery") && (settingsWord || has("saver")) -> SettingsTarget.BATTERY_SAVER
            else -> null
        }
        val settingsVerb = has("open", "launch", "show", "turn", "switch", "enable", "disable", "go", "take", "start")
        if (target != null && (settingsWord || settingsVerb)) return GbzCommand.OpenSettings(target)
        if (settingsWord && target == null && (settingsVerb || set.size <= 2)) return GbzCommand.OpenSettings(SettingsTarget.SYSTEM)

        // ---- device information ------------------------------------------------------------
        if (has("battery")) return GbzCommand.Battery
        if (has("storage", "space", "disk")) return GbzCommand.Storage
        if (has("memory", "ram")) return GbzCommand.Memory
        if (phrase("android version") || (has("android") && has("version"))) return GbzCommand.AndroidVersion
        if (has("screen", "display", "resolution", "dimensions", "dimension") && has("size", "resolution", "dimensions", "dimension")) return GbzCommand.ScreenSize
        if (phrase("device details") || (has("device", "phone", "model") && has("details", "info", "information", "specs", "about", "model"))) return GbzCommand.DeviceDetails

        // ---- time & date -------------------------------------------------------------------
        if (has("time") && !has("remind")) return GbzCommand.Time
        if (has("date", "day") || phrase("whats today") || phrase("what is today")) return GbzCommand.Date

        // ---- apps --------------------------------------------------------------------------
        val appWord = has("app", "apps", "application", "applications")
        if (has("search", "find", "look", "lookup") && appWord) {
            val q = n.replace(Regex("^.*?\\b(?:apps?|applications?)\\b"), "").replace(Regex("^\\s*(for|named|called)\\s+"), "").trim()
            return if (q.isBlank()) GbzCommand.ShowApps else GbzCommand.SearchApps(q)
        }
        if (phrase("installed") && (appWord || has("show", "list", "see")) || phrase("all apps") || phrase("app drawer") ||
            phrase("show apps") || phrase("show applications") || phrase("list apps")
        ) return GbzCommand.ShowApps
        if (has("favorites", "favourites", "favorite")) return GbzCommand.ShowFavorites
        if (phrase("last app") || phrase("previous app") || phrase("last used") || phrase("recent app") || phrase("recent apps")) return GbzCommand.LastApp
        if (has("history", "activity") && has("recent", "my", "show", "gbz")) return GbzCommand.RecentActivity

        // ---- open <app> --------------------------------------------------------------------
        openVerb.find(n)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotBlank()) return GbzCommand.OpenApp(q)
        }

        return GbzCommand.Unknown(raw.trim())
    }
}
