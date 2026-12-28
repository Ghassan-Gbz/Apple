package com.gbz.os.core.designsystem

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Motion preferences resolved from user settings. scale 0 = no animation, 0.5 = reduced, 1 = full. */
@Immutable
data class MotionSpec(val scale: Float = 1f, val decorative: Boolean = true) {
    fun duration(ms: Int): Int = (ms * scale).toInt()
    val enabled: Boolean get() = scale > 0f
    val decorativeEnabled: Boolean get() = decorative && scale > 0f
}

class Haptics(private val view: View?, private val enabled: Boolean) {
    fun tick() {
        if (enabled) view?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun heavy() {
        if (enabled) view?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

val LocalGbz = staticCompositionLocalOf { GbzThemes.Midnight }
val LocalMotion = staticCompositionLocalOf { MotionSpec() }
val LocalHaptics = staticCompositionLocalOf { Haptics(null, false) }

val GbzTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraLight, fontSize = 72.sp, letterSpacing = (-2).sp),
    displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontSize = 48.sp, letterSpacing = (-1).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 30.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.3.sp),
)

@Composable
private fun animated(c: Color, ms: Int): Color =
    animateColorAsState(c, tween(ms, easing = GbzMotion.Standard), label = "themeColor").value

/** Smoothly animates palette changes (theme transition). */
@Composable
fun animatePalette(target: GbzPalette, motion: MotionSpec): GbzPalette {
    val ms = motion.duration(GbzMotion.SLOW)
    return target.copy(
        background = animated(target.background, ms),
        backgroundAlt = animated(target.backgroundAlt, ms),
        surface = animated(target.surface, ms),
        glass = animated(target.glass, ms),
        border = animated(target.border, ms),
        accent = animated(target.accent, ms),
        accent2 = animated(target.accent2, ms),
        highlight = animated(target.highlight, ms),
        textPrimary = animated(target.textPrimary, ms),
        textSecondary = animated(target.textSecondary, ms),
    )
}

@Composable
fun GbzTheme(
    palette: GbzPalette,
    motion: MotionSpec,
    hapticsEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    val p = animatePalette(palette, motion)
    val view = LocalView.current
    val haptics = remember(view, hapticsEnabled) { Haptics(view, hapticsEnabled) }
    val scheme = if (p.isLight) {
        lightColorScheme(
            primary = p.accent, onPrimary = Color.White, secondary = p.accent2, tertiary = p.highlight,
            background = p.background, onBackground = p.textPrimary,
            surface = p.surface, onSurface = p.textPrimary, surfaceVariant = p.backgroundAlt,
            onSurfaceVariant = p.textSecondary, outline = p.border, error = p.danger,
        )
    } else {
        darkColorScheme(
            primary = p.accent, onPrimary = Color(0xFF05060F), secondary = p.accent2, tertiary = p.highlight,
            background = p.background, onBackground = p.textPrimary,
            surface = p.surface, onSurface = p.textPrimary, surfaceVariant = p.backgroundAlt,
            onSurfaceVariant = p.textSecondary, outline = p.border, error = p.danger,
        )
    }
    CompositionLocalProvider(LocalGbz provides p, LocalMotion provides motion, LocalHaptics provides haptics) {
        MaterialTheme(colorScheme = scheme, typography = GbzTypography, content = content)
    }
}
