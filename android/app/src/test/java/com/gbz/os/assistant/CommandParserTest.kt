package com.gbz.os.assistant

import com.gbz.os.assistant.commands.*
import com.gbz.os.core.navigation.Routes
import com.gbz.os.core.platform.AppInfo
import com.gbz.os.core.platform.SettingsTarget
import org.junit.Assert.*
import org.junit.Test

class CommandParserTest {
    private fun p(s: String) = CommandParser.parse(s, now = 1_700_000_000_000L)

    @Test fun opensApps() {
        assertEquals(GbzCommand.OpenApp("youtube"), p("Open YouTube"))
        assertEquals(GbzCommand.OpenApp("whatsapp"), p("can you please launch the WhatsApp app"))
        assertEquals(GbzCommand.OpenApp("camera"), p("open camera"))
    }

    @Test fun settingsTargets() {
        assertEquals(GbzCommand.OpenSettings(SettingsTarget.WIFI), p("open wi-fi settings"))
        assertEquals(GbzCommand.OpenSettings(SettingsTarget.BLUETOOTH), p("bluetooth settings"))
        assertEquals(GbzCommand.OpenSettings(SettingsTarget.DISPLAY), p("Open display settings"))
        assertEquals(GbzCommand.OpenSettings(SettingsTarget.SYSTEM), p("open settings"))
        assertEquals(GbzCommand.OpenSettings(SettingsTarget.WIFI), p("turn on wifi")) // honest: opens the settings page
    }

    @Test fun deviceInfoWithDifferentWordOrder() {
        assertEquals(GbzCommand.Battery, p("show battery"))
        assertEquals(GbzCommand.Battery, p("what's my battery level"))
        assertEquals(GbzCommand.Storage, p("how much storage do I have"))
        assertEquals(GbzCommand.Memory, p("show memory"))
        assertEquals(GbzCommand.AndroidVersion, p("what android version is this"))
        assertEquals(GbzCommand.DeviceDetails, p("show device details"))
    }

    @Test fun toleratesSpellingMistakes() {
        assertEquals(GbzCommand.Battery, p("show batery"))
        assertEquals(GbzCommand.OpenSettings(SettingsTarget.BLUETOOTH), p("open blutooth settings"))
        assertTrue(p("turn on flashligt") is GbzCommand.Flashlight)
    }

    @Test fun timeAndDate() {
        assertEquals(GbzCommand.Time, p("tell me the time"))
        assertEquals(GbzCommand.Time, p("what time is it"))
        assertEquals(GbzCommand.Date, p("show today's date"))
    }

    @Test fun flashlightOnOffAndAmbiguous() {
        assertEquals(GbzCommand.Flashlight(true), p("turn on flashlight"))
        assertEquals(GbzCommand.Flashlight(false), p("switch off the torch"))
        assertTrue("ambiguous commands must ask", p("flashlight") is GbzCommand.Clarify)
    }

    @Test fun reminders() {
        val add = p("remind me to call Ali in 30 minutes") as GbzCommand.AddReminder
        assertEquals("Call ali", add.title)
        val delta = add.triggerAt!! - 1_700_000_000_000L
        assertTrue("30 minutes from now (minute precision)", delta in 29 * 60_000L..30 * 60_000L)
        assertEquals(GbzCommand.ShowReminders, p("show my reminders"))
        assertTrue(p("delete reminder call ali") is GbzCommand.DeleteReminder)
        assertNull((p("remind me to stretch") as GbzCommand.AddReminder).triggerAt)
    }

    @Test fun notes() {
        assertEquals(GbzCommand.SaveNote("buy milk"), p("save note buy milk"))
        assertEquals(GbzCommand.SearchNotes("milk"), p("search notes for milk"))
    }

    @Test fun gbzCustomisation() {
        assertEquals(GbzCommand.ChangeTheme("emerald"), p("change theme to emerald"))
        assertEquals(GbzCommand.ChangeTheme("crimson"), p("use the crimson theme"))
        assertTrue(p("change theme") is GbzCommand.Clarify)
        assertEquals(GbzCommand.Navigate(Routes.studio("appearance"), "Theme studio"), p("open theme studio"))
        assertEquals(GbzCommand.Navigate(Routes.studio("gestures"), "Gesture settings"), p("open gesture settings"))
        assertEquals(GbzCommand.Navigate(Routes.studio("wallpaper"), "Wallpaper settings"), p("open wallpaper settings"))
        assertEquals(GbzCommand.Navigate(Routes.studio(), "GBZ settings"), p("open gbz settings"))
    }

    @Test fun focus() {
        assertEquals(GbzCommand.StartFocus(25), p("start focus 25 minutes"))
        assertEquals(GbzCommand.StopFocus, p("stop focus"))
    }

    @Test fun appSearchAndLists() {
        assertEquals(GbzCommand.SearchApps("maps"), p("search apps maps"))
        assertEquals(GbzCommand.ShowApps, p("show installed applications"))
        assertEquals(GbzCommand.ShowFavorites, p("show favorites"))
    }

    @Test fun unknownIsHonest() {
        assertTrue(p("what is the meaning of life") is GbzCommand.Unknown)
        assertTrue(p("   ") is GbzCommand.Unknown)
    }

    @Test fun matcherResolvesAliasesAndAmbiguity() {
        val apps = listOf(
            AppInfo("YouTube", "com.google.android.youtube", "A"),
            AppInfo("YouTube Music", "com.google.android.apps.youtube.music", "B"),
            AppInfo("Chrome", "com.android.chrome", "C"),
            AppInfo("Camera", "com.cam", "D"),
            AppInfo("Contacts", "com.contacts", "E"),
            AppInfo("Calendar", "com.cal", "F"),
        )
        assertEquals(MatchResult.Single(apps[0]), AppMatcher.resolve("youtube", apps))
        assertEquals(MatchResult.Single(apps[0]), AppMatcher.resolve("yt", apps))
        assertEquals(MatchResult.Single(apps[2]), AppMatcher.resolve("browser", apps))
        assertEquals(MatchResult.None, AppMatcher.resolve("nonexistentapp", apps))
        assertTrue(AppMatcher.resolve("c", apps) is MatchResult.None || AppMatcher.resolve("c", apps) is MatchResult.Multiple)
        assertEquals(MatchResult.Single(apps[2]), AppMatcher.resolve("chrom", apps))
    }

    @Test fun levenshtein() {
        assertEquals(0, CommandParser.levenshtein("abc", "abc"))
        assertEquals(1, CommandParser.levenshtein("battery", "batery"))
        assertEquals(3, CommandParser.levenshtein("kitten", "sitting"))
    }
}
