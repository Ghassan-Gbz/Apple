package com.gbz.os.assistant.commands

import com.gbz.os.core.platform.AppInfo

sealed interface MatchResult {
    data object None : MatchResult
    data class Single(val app: AppInfo) : MatchResult
    data class Multiple(val apps: List<AppInfo>) : MatchResult
}

/** Resolves a spoken/typed application name to installed apps using aliases and fuzzy matching. */
object AppMatcher {
    private val aliases: Map<String, List<String>> = mapOf(
        "yt" to listOf("youtube"),
        "fb" to listOf("facebook"),
        "ig" to listOf("instagram"),
        "insta" to listOf("instagram"),
        "wa" to listOf("whatsapp"),
        "whats app" to listOf("whatsapp"),
        "snap" to listOf("snapchat"),
        "x" to listOf("twitter", "x"),
        "gallery" to listOf("gallery", "photos"),
        "photos" to listOf("photos", "gallery"),
        "browser" to listOf("chrome", "browser", "firefox", "brave", "internet", "edge"),
        "internet" to listOf("internet", "chrome", "browser"),
        "messages" to listOf("messages", "messaging", "sms"),
        "sms" to listOf("messages", "messaging"),
        "mail" to listOf("gmail", "email", "mail"),
        "email" to listOf("gmail", "email", "mail"),
        "music" to listOf("music", "spotify"),
        "contacts" to listOf("contacts", "people"),
        "clock" to listOf("clock", "alarm"),
        "alarm" to listOf("clock", "alarm"),
        "files" to listOf("files", "file manager", "my files"),
        "calculator" to listOf("calculator", "calc"),
        "play store" to listOf("play store", "google play store"),
        "store" to listOf("play store"),
        "maps" to listOf("maps", "google maps"),
        "calendar" to listOf("calendar"),
    )

    fun score(query: String, app: AppInfo): Int {
        val q = query.lowercase().trim()
        val l = app.label.lowercase()
        val p = app.packageName.lowercase()
        if (q.isEmpty()) return 0
        if (l == q) return 100
        if (l.startsWith(q) && q.length >= 2) return 85
        val words = l.split(' ', '-', '_', '.')
        if (words.any { it.startsWith(q) } && q.length >= 3) return 70
        if (l.contains(q) && q.length >= 3) return 60
        if (q.length >= 4 && !q.contains(' ') && p.contains(q)) return 40
        if (q.length >= 5) {
            val d = CommandParser.levenshtein(l, q)
            val wordBest = words.filter { it.length >= 4 }.minOfOrNull { CommandParser.levenshtein(it, q) } ?: 99
            val best = minOf(d, wordBest)
            if (best <= 2) return 55 - best * 5
        }
        return 0
    }

    fun resolve(rawQuery: String, apps: List<AppInfo>): MatchResult {
        val q = CommandParser.normalize(rawQuery)
        if (q.isBlank() || apps.isEmpty()) return MatchResult.None
        val queries = (aliases[q] ?: emptyList()) + q
        val scored = apps.map { app -> app to queries.maxOf { score(it, app) } }
            .filter { it.second >= 40 }
            .sortedWith(compareByDescending<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() })
        if (scored.isEmpty()) return MatchResult.None
        val top = scored[0].second
        val second = scored.getOrNull(1)?.second ?: 0
        return if (scored.size == 1 || top - second >= 15) {
            MatchResult.Single(scored[0].first)
        } else {
            MatchResult.Multiple(scored.filter { top - it.second < 15 }.take(5).map { it.first })
        }
    }
}
