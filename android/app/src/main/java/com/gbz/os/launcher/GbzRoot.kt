package com.gbz.os.launcher

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gbz.os.AppContainer
import com.gbz.os.assistant.AssistantScreen
import com.gbz.os.backup.BackupScreen
import com.gbz.os.controlcenter.ControlCenterScreen
import com.gbz.os.core.datastore.AnimationLevel
import com.gbz.os.core.datastore.GbzSettings
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.navigation.Routes
import com.gbz.os.dashboard.DashboardScreen
import com.gbz.os.developer.AboutScreen
import com.gbz.os.developer.DiagnosticsScreen
import com.gbz.os.launcher.drawer.DrawerScreen
import com.gbz.os.launcher.home.HomeScreen
import com.gbz.os.launcher.search.SearchScreen
import com.gbz.os.personalization.StudioScreen
import com.gbz.os.privacy.PrivacyScreen
import com.gbz.os.productivity.FocusScreen
import com.gbz.os.productivity.NotesScreen
import com.gbz.os.productivity.RemindersScreen

private const val ASSISTANT_PATTERN = "assistant?cmd={cmd}"

@Composable
fun GbzRoot(container: AppContainer, s: GbzSettings) {
    val palette = GbzThemes.resolve(s.themeId, s.customHue)
    val motion = MotionSpec(
        scale = when (s.animationLevel) { AnimationLevel.OFF -> 0f; AnimationLevel.REDUCED -> 0.5f; AnimationLevel.NORMAL -> 1f },
        decorative = s.decorativeAnimations,
    )
    CompositionLocalProvider(LocalContainer provides container, LocalSettings provides s) {
        GbzTheme(palette, motion, s.haptics) { AppNav(container, s) }
    }
}

@Composable
private fun AppNav(container: AppContainer, s: GbzSettings) {
    val p = LocalGbz.current
    val m = LocalMotion.current
    val nav = rememberNavController()
    val launcherVm = gbzViewModel { LauncherViewModel(it) }
    val snackbar = remember { SnackbarHostState() }
    val startDestination = remember { if (s.onboardingDone) Routes.HOME else Routes.ONBOARDING }

    LaunchedEffect(Unit) { container.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(Unit) {
        container.homeEvents.collect {
            if (nav.currentDestination?.route != Routes.ONBOARDING) nav.popBackStack(Routes.HOME, inclusive = false)
        }
    }
    val go: (String) -> Unit = { route -> nav.navigate(route) { launchSingleTop = true } }
    val back: () -> Unit = { nav.popBackStack() }

    val enter: () -> EnterTransition = {
        if (!m.enabled) EnterTransition.None
        else fadeIn(tween(m.duration(GbzMotion.NORMAL), easing = GbzMotion.Emphasized)) +
            slideInVertically(tween(m.duration(GbzMotion.NORMAL), easing = GbzMotion.Emphasized)) { it / 12 }
    }
    val exit: () -> ExitTransition = { if (!m.enabled) ExitTransition.None else fadeOut(tween(m.duration(GbzMotion.FAST))) }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = nav, startDestination = startDestination,
            enterTransition = { enter() }, exitTransition = { exit() }, popEnterTransition = { enter() }, popExitTransition = { exit() },
        ) {
            composable(
                Routes.HOME,
                enterTransition = { if (m.enabled) fadeIn(tween(m.duration(GbzMotion.NORMAL))) else EnterTransition.None },
                popEnterTransition = { if (m.enabled) fadeIn(tween(m.duration(GbzMotion.NORMAL))) else EnterTransition.None },
                exitTransition = { if (m.enabled) fadeOut(tween(m.duration(GbzMotion.NORMAL))) + scaleOut(targetScale = 0.94f, animationSpec = tween(m.duration(GbzMotion.NORMAL))) else ExitTransition.None },
            ) { HomeScreen(launcherVm, s, go) }
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onFinished = { nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } } })
            }
            composable(
                Routes.DRAWER,
                enterTransition = { if (m.enabled) fadeIn(tween(m.duration(GbzMotion.NORMAL))) + slideInVertically(tween(m.duration(GbzMotion.SLOW), easing = GbzMotion.Emphasized)) { it / 3 } else EnterTransition.None },
                popExitTransition = { if (m.enabled) fadeOut(tween(m.duration(GbzMotion.NORMAL))) + slideOutVertically(tween(m.duration(GbzMotion.NORMAL))) { it / 3 } else ExitTransition.None },
            ) { DrawerScreen(launcherVm, s, back) }
            composable(Routes.SEARCH) {
                SearchScreen(launcherVm, back, go) { cmd -> go("assistant?cmd=${Uri.encode(cmd)}") }
            }
            composable(ASSISTANT_PATTERN, arguments = listOf(navArgument("cmd") { type = NavType.StringType; defaultValue = "" })) { e ->
                AssistantScreen(e.arguments?.getString("cmd")?.takeIf { it.isNotBlank() }, back, go)
            }
            composable(
                Routes.CONTROL,
                enterTransition = { if (m.enabled) fadeIn(tween(m.duration(GbzMotion.NORMAL))) + slideInVertically(tween(m.duration(GbzMotion.SLOW), easing = GbzMotion.Emphasized)) { -it / 4 } else EnterTransition.None },
            ) { ControlCenterScreen(back) }
            composable(Routes.DASHBOARD) { DashboardScreen(back) }
            composable(Routes.NOTES) { NotesScreen(back) }
            composable(Routes.REMINDERS) { RemindersScreen(back) }
            composable(Routes.FOCUS) { FocusScreen(back) }
            composable(Routes.PRIVACY) { PrivacyScreen(back) }
            composable(Routes.BACKUP) { BackupScreen(back) }
            composable(Routes.STUDIO_PATTERN, arguments = listOf(navArgument("section") { type = NavType.StringType; defaultValue = "" })) { e ->
                StudioScreen(e.arguments?.getString("section").orEmpty(), back, go)
            }
            composable(Routes.ABOUT) { AboutScreen(back, go) }
            composable(Routes.DIAGNOSTICS) { DiagnosticsScreen(back) }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp)) { data ->
            Snackbar(data, containerColor = p.surface, contentColor = p.textPrimary, actionColor = p.accent)
        }
    }
}
