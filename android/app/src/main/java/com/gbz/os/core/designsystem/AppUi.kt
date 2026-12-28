package com.gbz.os.core.designsystem

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbz.os.AppContainer
import com.gbz.os.core.datastore.GbzSettings
import com.gbz.os.core.platform.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
val LocalSettings = staticCompositionLocalOf { GbzSettings() }

@Composable
inline fun <reified VM : ViewModel> gbzViewModel(crossinline build: (AppContainer) -> VM): VM {
    val container = LocalContainer.current
    return viewModel(factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = build(container) as T
    })
}

/** Increments every time the screen resumes – used to refresh live system state (permissions, toggles). */
@Composable
fun rememberResumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    return tick
}

@Composable
fun AppIcon(app: AppInfo, size: Dp, modifier: Modifier = Modifier) {
    val repo = LocalContainer.current.apps
    val p = LocalGbz.current
    val bmp by produceState<ImageBitmap?>(initialValue = repo.cachedIcon(app), app.key) {
        if (value == null) value = repo.loadIcon(app)
    }
    val b = bmp
    if (b != null) {
        Image(bitmap = b, contentDescription = null, modifier = modifier.size(size))
    } else {
        Box(modifier.size(size).clip(RoundedCornerShape(size / 4)).background(p.glass), contentAlignment = Alignment.Center) {
            Text(app.label.take(1).uppercase(), color = p.textSecondary, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun AppTile(
    app: AppInfo,
    iconSize: Dp,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onWallpaper: Boolean = false,
) {
    val p = LocalGbz.current
    Column(
        modifier = modifier
            .widthIn(min = 64.dp)
            .bounceClick(onClick, onLongClick, role = Role.Button)
            .semantics(mergeDescendants = true) { contentDescription = app.label }
            .padding(GbzSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(app, iconSize)
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            Text(
                app.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    shadow = if (onWallpaper) Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1f), 6f) else null,
                ),
                color = if (onWallpaper && !p.isLight) Color.White else p.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

class WallpaperPreset(val name: String, val colors: List<Color>)

val WallpaperPresets = listOf(
    WallpaperPreset("Theme", emptyList()),
    WallpaperPreset("Nebula", listOf(Color(0xFF0B1030), Color(0xFF3A1C71), Color(0xFF1B4F9B))),
    WallpaperPreset("Aurora", listOf(Color(0xFF021B1A), Color(0xFF0B6E6A), Color(0xFF1B2A6B))),
    WallpaperPreset("Ocean", listOf(Color(0xFF020B1F), Color(0xFF0B3C74), Color(0xFF0F8FA8))),
    WallpaperPreset("Ember", listOf(Color(0xFF1A0508), Color(0xFF7A1530), Color(0xFFC2531D))),
    WallpaperPreset("Graphite", listOf(Color(0xFF08090B), Color(0xFF1B1D24), Color(0xFF2E3340))),
    WallpaperPreset("Dusk", listOf(Color(0xFF140A2E), Color(0xFF6B2D6F), Color(0xFFE9806E))),
)

fun wallpaperFile(context: android.content.Context) = File(context.filesDir, "wallpaper.jpg")

/** Draws the user's wallpaper (gradient, user image or animated aurora) with dim and blur applied. */
@Composable
fun WallpaperLayer(settings: GbzSettings, modifier: Modifier = Modifier) {
    val p = LocalGbz.current
    val motion = LocalMotion.current
    val context = LocalContext.current
    Box(modifier.fillMaxSize()) {
        val preset = WallpaperPresets.getOrElse(settings.wallpaperGradient) { WallpaperPresets[0] }
        val colors = if (preset.colors.isEmpty()) listOf(p.background, p.backgroundAlt, p.background) else preset.colors
        when (settings.wallpaperKind) {
            "image" -> {
                val img by produceState<ImageBitmap?>(null, settings.wallpaperVersion) {
                    value = withContext(Dispatchers.IO) {
                        runCatching { BitmapFactory.decodeFile(wallpaperFile(context).path)?.asImageBitmap() }.getOrNull()
                    }
                }
                val b = img
                if (b != null) {
                    val blurMod = if (settings.wallpaperBlur > 0f && Build.VERSION.SDK_INT >= 31) Modifier.blur(settings.wallpaperBlur.dp) else Modifier
                    Image(
                        bitmap = b, contentDescription = null, contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(settings.wallpaperOffsetX * 2f - 1f, 0f),
                        modifier = Modifier.fillMaxSize().then(blurMod)
                            .graphicsLayer { scaleX = settings.wallpaperZoom; scaleY = settings.wallpaperZoom },
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)))
                }
            }
            "aurora" -> AuroraBackground(colors.first(), p, motion)
            else -> Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors, Offset.Zero, Offset(900f, 2400f))))
        }
        if (settings.wallpaperDim > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = settings.wallpaperDim)))
        }
    }
}

@Composable
private fun AuroraBackground(base: Color, p: GbzPalette, motion: MotionSpec) {
    val t = if (motion.decorativeEnabled) {
        val tr = rememberInfiniteTransition(label = "aurora")
        tr.animateFloat(0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse), label = "t").value
    } else 0.5f
    Canvas(Modifier.fillMaxSize().background(base)) {
        val w = size.width
        val h = size.height
        fun blob(color: Color, cx: Float, cy: Float, r: Float) = drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), Offset(cx, cy), r), r, Offset(cx, cy),
        )
        blob(p.accent, w * (0.2f + 0.5f * t), h * 0.25f, w * 0.9f)
        blob(p.accent2, w * (0.9f - 0.6f * t), h * 0.55f, w * 0.8f)
        blob(p.highlight, w * (0.3f + 0.3f * t), h * (0.9f - 0.2f * t), w * 0.7f)
    }
}
