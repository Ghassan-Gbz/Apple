package com.gbz.os.search

import com.gbz.os.launcher.search.LocalSearch
import com.gbz.os.launcher.search.SearchItem
import com.gbz.os.launcher.search.SearchKind
import org.junit.Assert.*
import org.junit.Test

class LocalSearchTest {
    private val items = listOf(
        SearchItem("app:a", SearchKind.APP, "Camera", "com.cam"),
        SearchItem("app:b", SearchKind.APP, "Calculator", "com.calc"),
        SearchItem("app:c", SearchKind.APP, "Google Maps", "com.maps"),
        SearchItem("route:t", SearchKind.SETTING, "Themes & accent colour", "Personalization", "dark light emerald"),
        SearchItem("note:1", SearchKind.NOTE, "Shopping list", "milk eggs bread", "milk eggs bread"),
        SearchItem("rem:1", SearchKind.REMINDER, "Call Ali", "Reminder"),
    )

    @Test fun emptyQueryReturnsNothing() = assertTrue(LocalSearch.search("  ", items).isEmpty())

    @Test fun prefixAndWordStartMatch() {
        assertEquals("Camera", LocalSearch.search("cam", items).first().title)
        assertEquals("Google Maps", LocalSearch.search("maps", items).first().title)
    }

    @Test fun keywordsAndSubtitlesMatch() {
        assertEquals("route:t", LocalSearch.search("emerald", items).single().id)
        assertEquals("note:1", LocalSearch.search("milk", items).single().id)
    }

    @Test fun allTokensMustMatch() {
        assertTrue(LocalSearch.search("camera zzz", items).isEmpty())
        assertEquals("Call Ali", LocalSearch.search("call ali", items).single().title)
    }

    @Test fun smallTypoStillFindsApp() = assertEquals("Calculator", LocalSearch.search("calculater", items).first().title)

    @Test fun resultsAreGroupedAndLimited() {
        val many = (1..20).map { SearchItem("app:$it", SearchKind.APP, "App $it", "pkg$it") }
        assertEquals(6, LocalSearch.search("app", many).size)
    }
}
