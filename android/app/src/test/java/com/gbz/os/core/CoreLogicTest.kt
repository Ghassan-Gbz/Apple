package com.gbz.os.core

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.gbz.os.core.datastore.*
import com.gbz.os.core.designsystem.GbzThemes
import com.gbz.os.core.platform.*
import org.junit.Assert.*
import org.junit.Test

class CoreLogicTest {
    @Test fun nineBuiltInThemesWithUniqueIds() {
        assertEquals(9, GbzThemes.all.size)
        assertEquals(9, GbzThemes.all.map { it.id }.toSet().size)
        assertTrue(GbzThemes.PremiumLight.isLight)
        assertEquals("midnight", GbzThemes.byId("does-not-exist").id)
    }

    @Test fun customAccentChangesAccentOnly() {
        val base = GbzThemes.byId("emerald")
        val custom = GbzThemes.resolve("emerald", 300f)
        assertEquals(base.background, custom.background)
        assertNotEquals(base.accent, custom.accent)
        assertEquals(base, GbzThemes.resolve("emerald", -1f))
    }

    @Test fun themeSelectionSurvivesPreferenceRoundTrip() {
        val prefs = mutablePreferencesOf(K.themeId to "crimson", K.customHue to 120f, K.animationLevel to "REDUCED", K.pageCount to 3)
        val s = prefs.toSettings()
        assertEquals("crimson", s.themeId); assertEquals(120f, s.customHue); assertEquals(AnimationLevel.REDUCED, s.animationLevel); assertEquals(3, s.pageCount)
    }

    @Test fun defaultsAndClampingProtectAgainstCorruptValues() {
        val d = mutablePreferencesOf().toSettings()
        assertEquals("midnight", d.themeId); assertFalse(d.onboardingDone)
        val bad = mutablePreferencesOf(K.gridColumns to 99, K.pageCount to -4, K.animationLevel to "???", K.swipeUp to "NOPE").toSettings()
        assertEquals(6, bad.gridColumns); assertEquals(1, bad.pageCount); assertEquals(AnimationLevel.NORMAL, bad.animationLevel)
        assertEquals(GestureAction.OPEN_DRAWER, bad.swipeUp)
    }

    @Test fun gestureConfiguration() {
        val d = GbzSettings()
        assertEquals(GestureAction.OPEN_DRAWER, d.swipeUp)
        assertEquals(GestureAction.OPEN_SEARCH, d.swipeDown)
        assertEquals(GestureAction.EDIT_HOME, d.longPress)
        val s = mutablePreferencesOf(K.doubleTap to GestureAction.OPEN_CONTROL_CENTER.name).toSettings()
        assertEquals(GestureAction.OPEN_CONTROL_CENTER, s.doubleTap)
        assertEquals(GestureAction.NONE, GestureAction.fromName("NONE", GestureAction.OPEN_DRAWER))
    }

    @Test fun permissionInterpretation() {
        assertEquals(PermState.GRANTED, PermissionInterpreter.interpret(true, true, false))
        assertEquals(PermState.NOT_GRANTED, PermissionInterpreter.interpret(true, false, false))
        assertEquals(PermState.DENIED_BEFORE, PermissionInterpreter.interpret(true, false, true))
        assertEquals(PermState.NOT_REQUIRED, PermissionInterpreter.interpret(false, false, false))
    }

    @Test fun byteFormatting() {
        assertEquals("512 B", Format.bytes(512)); assertEquals("1.0 KB", Format.bytes(1024)); assertEquals("1.5 GB", Format.bytes(1610612736L))
    }

    @Test fun storageMath() {
        val s = StorageState(1000, 50)
        assertEquals(950, s.usedBytes); assertTrue(s.isLow); assertFalse(StorageState(1000, 500).isLow)
        assertEquals(0.95f, s.usedFraction, 0.001f)
    }
}
