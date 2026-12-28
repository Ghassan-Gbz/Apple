package com.gbz.os.personalization

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbz.os.AppContainer
import com.gbz.os.core.datastore.*
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.navigation.Routes
import com.gbz.os.widgets.ClockWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Section(val id: String, val title: String, val subtitle: String, val icon: ImageVector)

private val sections = listOf(
    Section("appearance", "Appearance", "Themes and accent colour", Icons.Rounded.Palette),
    Section("home", "Home screen", "Pages, greeting, grid", Icons.Rounded.Home),
    Section("icons", "Icons", "Size and labels", Icons.Rounded.Apps),
    Section("widgets", "Widgets", "Built-in GBZ widgets", Icons.Rounded.Widgets),
    Section("wallpaper", "Wallpaper", "Gradient, photo, aurora", Icons.Rounded.Wallpaper),
    Section("animations", "Animations", "Motion and haptics", Icons.Rounded.Animation),
    Section("clock", "Clock", "Style and format", Icons.Rounded.Schedule),
    Section("gestures", "Gestures", "Swipes, taps, long press", Icons.Rounded.Gesture),
    Section("search", "Search", "History and sources", Icons.Rounded.Search),
    Section("assistant", "Assistant", "GBZ AI options", Icons.Rounded.AutoAwesome),
    Section("control", "Control center", "Tiles and layout", Icons.Rounded.Tune),
    Section("privacy", "Privacy", "Permissions explained", Icons.Rounded.PrivacyTip),
    Section("backup", "Backup", "Export and restore", Icons.Rounded.Backup),
    Section("about", "Developer information", "Version and credits", Icons.Rounded.Info),
)

@Composable
fun StudioScreen(initialSection: String, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val p = LocalGbz.current
    val container = LocalContainer.current
    val s = LocalSettings.current
    var section by rememberSaveable { mutableStateOf(initialSection) }
    var confirmReset by remember { mutableStateOf(false) }
    val external = mapOf("control" to Routes.CONTROL, "privacy" to Routes.PRIVACY, "backup" to Routes.BACKUP, "about" to Routes.ABOUT)
    LaunchedEffect(section) { external[section]?.let { onNavigate(it); section = "" } }
    BackHandler(enabled = section.isNotEmpty()) { section = "" }
    val current = sections.firstOrNull { it.id == section }

    GbzScreen(current?.title ?: "Personalization", onBack = { if (section.isNotEmpty()) section = "" else onBack() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
            when (current?.id) {
                null -> {
                    ThemePreview()
                    sections.forEach { sec ->
                        GlassPanel(Modifier.fillMaxWidth(), onClick = { section = sec.id }, contentPadding = GbzSpacing.md) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(sec.icon, null, tint = p.highlight, modifier = Modifier.size(GbzIconSize.md))
                                Spacer(Modifier.width(GbzSpacing.lg))
                                Column(Modifier.weight(1f)) {
                                    Text(sec.title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    Text(sec.subtitle, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                                }
                                Icon(Icons.Rounded.ChevronRight, null, tint = p.textSecondary)
                            }
                        }
                    }
                    GhostButton("Reset personalization to defaults", { confirmReset = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.RestartAlt)
                }
                "appearance" -> Appearance(s, container)
                "home" -> { HomeSettings(s, container); WidgetToggles(s, container) }
                "icons" -> IconSettings(s, container)
                "widgets" -> WidgetToggles(s, container)
                "wallpaper" -> Wallpaper(s, container)
                "animations" -> Animations(s, container)
                "clock" -> ClockSettings(s, container)
                "gestures" -> Gestures(s, container)
                "search" -> SearchSettings(s, container)
                "assistant" -> {
                    ToggleRow("Speak responses aloud", "Uses your device's text-to-speech engine, if installed", s.speakResponses, { container.settings.put(K.speakResponses, it) })
                    Text("GBZ AI is a fully offline command assistant. No cloud AI is included or required.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    GhostButton("Open GBZ AI", { onNavigate(Routes.ASSISTANT) })
                }
            }
            Spacer(Modifier.height(GbzSpacing.xl))
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false }, containerColor = p.surface,
            title = { Text("Reset personalization?", color = p.textPrimary) },
            text = { Text("Theme, wallpaper settings, gestures, widgets and layout options return to defaults. Your apps, notes and reminders are not affected.", color = p.textSecondary) },
            confirmButton = { TextButton(onClick = { confirmReset = false; container.appScope.launch { container.settings.resetAppearance() } }) { Text("Reset", color = p.danger) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel", color = p.textSecondary) } },
        )
    }
}

@Composable
private fun ThemePreview() {
    val p = LocalGbz.current
    GlassPanel(Modifier.fillMaxWidth(), highlight = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GbzLogo(56.dp)
            Spacer(Modifier.width(GbzSpacing.lg))
            Column {
                Text("Live preview", style = MaterialTheme.typography.labelMedium, color = p.highlight)
                Text(p.name, style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                Text("Changes apply instantly and are saved automatically.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
            }
        }
    }
}

@Composable
private fun <T> Choices(title: String, options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    val p = LocalGbz.current
    Text(title, style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
        options.forEach { (label, value) -> GbzChip(label, value == selected, { onSelect(value) }) }
    }
}

@Composable
private fun Appearance(s: GbzSettings, c: AppContainer) {
    val p = LocalGbz.current
    Text("Theme", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
    GbzThemes.all.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
            row.forEach { t ->
                val sel = s.themeId == t.id
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(GbzRadius.md))
                        .border(if (sel) 2.dp else 1.dp, if (sel) t.accent else p.border, RoundedCornerShape(GbzRadius.md))
                        .bounceClick({ c.settings.put(K.themeId, t.id) }, role = androidx.compose.ui.semantics.Role.RadioButton)
                        .semantics { contentDescription = "${t.name} theme" + if (sel) ", selected" else "" },
                ) {
                    Box(Modifier.fillMaxWidth().height(56.dp).background(Brush.linearGradient(listOf(t.background, t.backgroundAlt)))) {
                        Row(Modifier.align(Alignment.BottomStart).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(t.accent, t.accent2, t.highlight).forEach { Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(it)) }
                        }
                        if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = t.highlight, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp))
                    }
                    Text(t.name, style = MaterialTheme.typography.labelMedium, color = p.textPrimary, modifier = Modifier.padding(8.dp), maxLines = 1)
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Spacer(Modifier.height(GbzSpacing.sm))
    ToggleRow("Custom accent colour", "Replaces the theme's accent with your own hue", s.customHue >= 0f, { c.settings.put(K.customHue, if (it) 265f else -1f) })
    if (s.customHue >= 0f) {
        GbzSlider("Hue", s.customHue, { c.settings.put(K.customHue, it) }, 0f..360f, "${s.customHue.toInt()}°")
        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Brush.horizontalGradient(listOf(p.accent, p.accent2, p.highlight))))
    }
}

@Composable
private fun HomeSettings(s: GbzSettings, c: AppContainer) {
    val p = LocalGbz.current
    var name by remember { mutableStateOf(s.userName) }
    GbzTextField(name, { name = it.take(24); c.settings.put(K.userName, name) }, "Your name (shown in the greeting)", imeAction = androidx.compose.ui.text.input.ImeAction.Done)
    Choices("Home pages", listOf("1" to 1, "2" to 2, "3" to 3), s.pageCount) { c.settings.put(K.pageCount, it) }
    Text("Page 1: favorites • Page 2: widgets & quick actions • Page 3: folders", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
    Choices("Default page", (0 until s.pageCount).map { "Page ${it + 1}" to it }, s.defaultPage) { c.settings.put(K.defaultPage, it) }
    Choices("Grid columns", listOf(3, 4, 5, 6).map { "$it" to it }, s.gridColumns) { c.settings.put(K.gridColumns, it) }
    Choices("App drawer layout", listOf("Grid" to DrawerLayout.GRID, "List" to DrawerLayout.LIST), s.drawerLayout) { c.settings.put(K.drawerLayout, it.name) }
}

@Composable
private fun WidgetToggles(s: GbzSettings, c: AppContainer) {
    SectionHeader("Built-in widgets")
    WidgetIds.all.forEach { (id, label) ->
        ToggleRow(label, null, id in s.widgets, { on -> c.settings.put(K.widgets, if (on) s.widgets + id else s.widgets - id) })
    }
    Text("Third-party Android widgets are not part of this release.", style = MaterialTheme.typography.bodySmall, color = LocalGbz.current.textSecondary)
}

@Composable
private fun IconSettings(s: GbzSettings, c: AppContainer) {
    GbzSlider("Icon size", s.iconScale, { c.settings.put(K.iconScale, it) }, 0.7f..1.3f, "${(s.iconScale * 100).toInt()}%")
    ToggleRow("Show app labels", null, s.showLabels, { c.settings.put(K.showLabels, it) })
    val apps = c.apps.apps.value.take(4)
    Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.md)) { apps.forEach { AppTile(it, GbzIconSize.app * s.iconScale, s.showLabels, {}, null) } }
}

@Composable
private fun Animations(s: GbzSettings, c: AppContainer) {
    Choices("Animation intensity", AnimationLevel.entries.map { it.label to it }, s.animationLevel) { c.settings.put(K.animationLevel, it.name) }
    ToggleRow("Decorative animation", "Animated aurora wallpaper, pulsing effects", s.decorativeAnimations, { c.settings.put(K.decorativeAnimations, it) })
    ToggleRow("Haptic feedback", "Light vibration on taps and long-presses, where supported", s.haptics, { c.settings.put(K.haptics, it) })
    Text("“Off” is the reduced-motion mode: screens change instantly.", style = MaterialTheme.typography.bodySmall, color = LocalGbz.current.textSecondary)
}

@Composable
private fun ClockSettings(s: GbzSettings, c: AppContainer) {
    GlassPanel(Modifier.fillMaxWidth()) { ClockWidget(s, null) }
    Choices("Clock style", ClockStyle.entries.map { it.label to it }, s.clockStyle) { c.settings.put(K.clockStyle, it.name) }
    ToggleRow("24-hour time", null, s.use24h, { c.settings.put(K.use24h, it) })
}

@Composable
private fun Gestures(s: GbzSettings, c: AppContainer) {
    val p = LocalGbz.current
    @Composable fun picker(title: String, value: GestureAction, key: androidx.datastore.preferences.core.Preferences.Key<String>) {
        var open by remember { mutableStateOf(false) }
        GlassPanel(Modifier.fillMaxWidth(), onClick = { open = true }, onClickLabel = "Change $title", contentPadding = GbzSpacing.md) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleSmall, color = p.textPrimary); Text(value.label, style = MaterialTheme.typography.bodySmall, color = p.highlight) }
                Icon(Icons.Rounded.ArrowDropDown, null, tint = p.textSecondary)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                GestureAction.entries.forEach { a -> DropdownMenuItem(text = { Text(a.label) }, onClick = { c.settings.put(key, a.name); open = false }) }
            }
        }
    }
    picker("Swipe up", s.swipeUp, K.swipeUp)
    picker("Swipe down", s.swipeDown, K.swipeDown)
    picker("Double tap", s.doubleTap, K.doubleTap)
    picker("Long press on home", s.longPress, K.longPress)
    Text("Horizontal swipes always switch home pages. Gestures only work inside GBZ OS; they never intercept other apps.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
}

@Composable
private fun SearchSettings(s: GbzSettings, c: AppContainer) {
    ToggleRow("Remember recent searches", "Stored only on this device", s.searchHistoryEnabled, { c.settings.put(K.searchHistoryEnabled, it) })
    ToggleRow("Include notes in search", null, s.searchNotes, { c.settings.put(K.searchNotes, it) })
    GhostButton("Clear search history", { c.appScope.launch { runCatching { c.db.searchHistoryDao().clear() }; c.messages.tryEmit("Search history cleared") } })
}

@Composable
private fun Wallpaper(s: GbzSettings, c: AppContainer) {
    val p = LocalGbz.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) c.appScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { importWallpaper(context, uri) }.getOrDefault(false) }
            if (ok) c.settings.putAll { it[K.wallpaperKind] = "image"; it[K.wallpaperVersion] = System.currentTimeMillis(); it[K.wallpaperZoom] = 1f; it[K.wallpaperOffsetX] = 0.5f }
            else c.messages.tryEmit("That image couldn't be used as a wallpaper.")
        }
    }
    Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(GbzRadius.lg)).border(1.dp, p.border, RoundedCornerShape(GbzRadius.lg))) {
        WallpaperLayer(s)
        Text("Preview", Modifier.align(Alignment.BottomStart).padding(12.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
    Choices("Type", listOf("Gradient" to "gradient", "Photo" to "image", "Animated aurora" to "aurora"), s.wallpaperKind) { c.settings.put(K.wallpaperKind, it) }
    if (s.wallpaperKind != "image") Choices("Gradient", WallpaperPresets.mapIndexed { i, w -> w.name to i }, s.wallpaperGradient) { c.settings.put(K.wallpaperGradient, it) }
    PrimaryButton("Choose a photo", { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, icon = Icons.Rounded.AddPhotoAlternate)
    if (s.wallpaperKind == "image") {
        GbzSlider("Zoom", s.wallpaperZoom, { c.settings.put(K.wallpaperZoom, it) }, 1f..2.5f, "${(s.wallpaperZoom * 100).toInt()}%")
        GbzSlider("Horizontal position", s.wallpaperOffsetX, { c.settings.put(K.wallpaperOffsetX, it) })
        GbzSlider("Blur", s.wallpaperBlur, { c.settings.put(K.wallpaperBlur, it) }, 0f..30f, if (android.os.Build.VERSION.SDK_INT >= 31) "${s.wallpaperBlur.toInt()}" else "Needs Android 12+")
    }
    GbzSlider("Dark overlay", s.wallpaperDim, { c.settings.put(K.wallpaperDim, it) }, 0f..0.9f, "${(s.wallpaperDim * 100).toInt()}%")
    Text("Your photo is copied into GBZ OS's private storage (downscaled). The original is never modified.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
}

/** Decodes with a bounded sample size to keep memory low, then stores a JPEG copy privately. */
private fun importWallpaper(context: android.content.Context, uri: Uri): Boolean {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0) return false
    var sample = 1
    while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2400) sample *= 2
    val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return false
    wallpaperFile(context).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    bmp.recycle()
    return true
}
