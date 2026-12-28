package com.gbz.os.launcher.search

import com.gbz.os.assistant.commands.CommandParser

enum class SearchKind(val label: String) {
    APP("Apps"), FAVORITE("Favorites"), SETTING("GBZ settings"), COMMAND("Commands"), NOTE("Notes"), REMINDER("Reminders"),
}

data class SearchItem(
    val id: String,
    val kind: SearchKind,
    val title: String,
    val subtitle: String = "",
    val keywords: String = "",
)

/** Pure, offline, instant local search. Nothing is sent anywhere. */
object LocalSearch {
    fun score(query: String, item: SearchItem): Int {
        val tokens = query.lowercase().trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return 0
        val title = item.title.lowercase()
        val words = title.split(' ', '-', '_', '.', '/')
        val keywords = item.keywords.lowercase()
        val subtitle = item.subtitle.lowercase()
        var total = 0
        for (t in tokens) {
            val s = when {
                title == t -> 120
                title.startsWith(t) -> 100
                words.any { it.startsWith(t) } -> 80
                title.contains(t) -> 60
                keywords.contains(t) -> 40
                subtitle.contains(t) -> 30
                t.length >= 5 && words.any { it.length >= 4 && CommandParser.levenshtein(it, t) <= 1 } -> 35
                else -> 0
            }
            if (s == 0) return 0
            total += s
        }
        return total / tokens.size
    }

    fun search(query: String, items: List<SearchItem>, maxPerKind: Int = 6): List<SearchItem> {
        if (query.isBlank()) return emptyList()
        return items.asSequence()
            .map { it to score(query, it) }
            .filter { it.second > 0 }
            .groupBy { it.first.kind }
            .toSortedMap()
            .flatMap { (_, list) ->
                list.sortedWith(compareByDescending<Pair<SearchItem, Int>> { it.second }.thenBy { it.first.title.lowercase() })
                    .take(maxPerKind).map { it.first }
            }
    }
}
