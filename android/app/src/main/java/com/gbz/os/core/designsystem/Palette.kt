package com.gbz.os.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** A complete colour palette. Every built-in theme is a [GbzPalette]. */
@Immutable
data class GbzPalette(
    val id: String,
    val name: String,
    val isLight: Boolean,
    val background: Color,
    val backgroundAlt: Color,
    val surface: Color,
    val glass: Color,
    val border: Color,
    val accent: Color,
    val accent2: Color,
    val highlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val danger: Color,
    val success: Color,
)

object GbzThemes {
    private fun dark(
        id: String, name: String, bg: Long, bgAlt: Long, accent: Long, accent2: Long, highlight: Long,
    ) = GbzPalette(
        id = id, name = name, isLight = false,
        background = Color(bg), backgroundAlt = Color(bgAlt),
        surface = Color(0xFF12162C).copy(alpha = 0.92f),
        glass = Color.White.copy(alpha = 0.075f),
        border = Color.White.copy(alpha = 0.13f),
        accent = Color(accent), accent2 = Color(accent2), highlight = Color(highlight),
        textPrimary = Color(0xFFF4F6FF), textSecondary = Color(0xFFA9B1D6),
        danger = Color(0xFFFF6B7F), success = Color(0xFF3DDC97),
    )

    val Midnight = dark("midnight", "Midnight", 0xFF070A1A, 0xFF151A3C, 0xFF7C6CFF, 0xFF3D8BFF, 0xFF22E3FF)
    val DeepSpace = dark("deep_space", "Deep Space", 0xFF05050F, 0xFF1C1038, 0xFF9B5CFF, 0xFF5B6CFF, 0xFFB28DFF)
    val CyberBlue = dark("cyber_blue", "Cyber Blue", 0xFF030B1C, 0xFF07264F, 0xFF2F80FF, 0xFF00B7FF, 0xFF4DF0FF)
    val NeonViolet = dark("neon_violet", "Neon Violet", 0xFF0B0518, 0xFF2B0B4D, 0xFFB347FF, 0xFF7B2FFF, 0xFFFF5CE1)
    val ArcticCyan = dark("arctic_cyan", "Arctic Cyan", 0xFF04141A, 0xFF0A3642, 0xFF22D3EE, 0xFF38BDF8, 0xFFA5F3FC)
    val Emerald = dark("emerald", "Emerald", 0xFF031411, 0xFF0A3B2F, 0xFF10D58A, 0xFF14B8A6, 0xFF6EE7B7)
    val Crimson = dark("crimson", "Crimson", 0xFF14040A, 0xFF3B0B1D, 0xFFF43F5E, 0xFFFB7185, 0xFFFFA8B8)
    val MinimalBlack = dark("minimal_black", "Minimal Black", 0xFF000000, 0xFF0E0E10, 0xFFE5E7EB, 0xFF9CA3AF, 0xFFFFFFFF)
        .copy(surface = Color(0xFF101012), glass = Color.White.copy(alpha = 0.06f))

    val PremiumLight = GbzPalette(
        id = "premium_light", name = "Premium Light", isLight = true,
        background = Color(0xFFF5F7FF), backgroundAlt = Color(0xFFDDE3FF),
        surface = Color.White.copy(alpha = 0.95f),
        glass = Color.White.copy(alpha = 0.62f),
        border = Color(0xFF1B2250).copy(alpha = 0.12f),
        accent = Color(0xFF5144E8), accent2 = Color(0xFF2563EB), highlight = Color(0xFF0E7490),
        textPrimary = Color(0xFF0E1330), textSecondary = Color(0xFF4A5278),
        danger = Color(0xFFD7263D), success = Color(0xFF16A06A),
    )

    val all: List<GbzPalette> = listOf(
        Midnight, DeepSpace, CyberBlue, NeonViolet, ArcticCyan, Emerald, Crimson, MinimalBlack, PremiumLight,
    )

    fun byId(id: String?): GbzPalette = all.firstOrNull { it.id == id } ?: Midnight

    /** Build the palette to use given a stored theme id and optional custom accent hue (negative = none). */
    fun resolve(id: String?, customHue: Float): GbzPalette {
        val base = byId(id)
        if (customHue < 0f) return base
        val hue = customHue.coerceIn(0f, 360f)
        val sat = if (base.isLight) 0.78f else 0.62f
        val v = if (base.isLight) 0.82f else 1f
        return base.copy(
            accent = Color.hsv(hue, sat, v),
            accent2 = Color.hsv((hue + 35f) % 360f, (sat + 0.1f).coerceAtMost(1f), v),
            highlight = Color.hsv((hue + 160f) % 360f, 0.5f, if (base.isLight) 0.6f else 1f),
        )
    }
}
