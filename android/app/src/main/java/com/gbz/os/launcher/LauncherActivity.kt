package com.gbz.os.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbz.os.GbzApp
import com.gbz.os.core.designsystem.GbzThemes

/**
 * The single activity. Registered for HOME + DEFAULT (so Android offers it as a home app)
 * and LAUNCHER (so it also appears in the normal app list).
 */
class LauncherActivity : ComponentActivity() {
    private val container get() = (application as GbzApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { container.settingsState.value == null }
        setContent {
            val settings by container.settingsState.collectAsStateWithLifecycle()
            val s = settings
            if (s == null) {
                Box(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF070A1A)))
            } else {
                val light = GbzThemes.byId(s.themeId).isLight
                DisposableEffect(light) {
                    enableEdgeToEdge(
                        statusBarStyle = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT),
                    )
                    onDispose { }
                }
                GbzRoot(container, s)
            }
        }
    }

    /** Pressing Home while GBZ OS is already running returns to the home screen. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            container.homeEvents.tryEmit(Unit)
        }
    }
}
