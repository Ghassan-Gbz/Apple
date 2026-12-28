package com.gbz.os

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gbz.os.core.designsystem.*
import org.junit.Rule
import org.junit.Test

/** Component-level UI tests (run on an emulator/device with `connectedDebugAndroidTest`). */
class DesignSystemUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun themeSwitchingUpdatesTheTree() {
        var palette by mutableStateOf(GbzThemes.Midnight)
        rule.setContent { GbzTheme(palette, MotionSpec(0f, false), false) { Text(LocalGbz.current.name) } }
        rule.onNodeWithText("Midnight").assertExists()
        palette = GbzThemes.Emerald
        rule.waitForIdle()
        rule.onNodeWithText("Emerald").assertExists()
    }

    @Test fun errorStateOffersRetry() {
        var retried = false
        rule.setContent { GbzTheme(GbzThemes.Midnight, MotionSpec(0f, false), false) { ErrorState("Boom", { retried = true }) } }
        rule.onNodeWithText("Boom").assertExists()
        rule.onNodeWithText("Try again").performClick()
        assert(retried)
    }

    @Test fun emptyStateIsShown() {
        rule.setContent { GbzTheme(GbzThemes.Midnight, MotionSpec(0f, false), false) { EmptyState(Icons.Rounded.Apps, "Nothing here", "Add something") } }
        rule.onNodeWithText("Nothing here").assertExists()
    }
}
