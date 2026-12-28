package com.gbz.os.launcher.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbz.os.core.datastore.GbzSettings
import com.gbz.os.core.datastore.GestureAction
import com.gbz.os.core.datastore.WidgetIds
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.navigation.Routes
import com.gbz.os.core.platform.AppInfo
import com.gbz.os.launcher.FolderUi
import com.gbz.os.launcher.LauncherViewModel
import com.gbz.os.launcher.shortcuts.AppActionSheet
import com.gbz.os.launcher.shortcuts.FolderDialog
import com.gbz.os.launcher.shortcuts.NameDialog
import com.gbz.os.widgets.*
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: LauncherViewModel, settings: GbzSettings, onNavigate: (String) -> Unit) {
    val p = LocalGbz.current
    val state by vm.ui.collectAsStateWithLifecycle()
    val battery by vm.battery.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val pages = settings.pageCount.coerceIn(1, 3)
    val defaultPage = settings.defaultPage.coerceIn(0, pages - 1)
    val pagerState = rememberPagerState(initialPage = defaultPage) { pages }
    val scope = rememberCoroutineScope()
    var sheetApp by remember { mutableStateOf<AppInfo?>(null) }
    var openFolder by remember { mutableStateOf<FolderUi?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }

    // Home is the root: Back never leaves the launcher, it returns to the default page.
    BackHandler(enabled = true) { scope.launch { pagerState.animateScrollToPage(defaultPage) } }

    val perform: (GestureAction) -> Unit = { action ->
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_DRAWER -> onNavigate(Routes.DRAWER)
            GestureAction.OPEN_SEARCH -> onNavigate(Routes.SEARCH)
            GestureAction.OPEN_ASSISTANT -> onNavigate(Routes.ASSISTANT)
            GestureAction.OPEN_CONTROL_CENTER -> onNavigate(Routes.CONTROL)
            GestureAction.OPEN_PERSONALIZE -> onNavigate(Routes.studio())
            GestureAction.EDIT_HOME -> showEditor = true
        }
    }
    val onUp by rememberUpdatedState { perform(settings.swipeUp) }
    val onDown by rememberUpdatedState { perform(settings.swipeDown) }
    val onDouble by rememberUpdatedState { perform(settings.doubleTap) }
    val onLong by rememberUpdatedState { perform(settings.longPress) }

    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onDouble() }, onLongPress = { onLong() }) }
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -110f) onUp() else if (total > 140f) onDown(); total = 0f },
                    onDragCancel = { total = 0f },
                ) { _, dy -> total += dy }
            },
    ) {
        WallpaperLayer(settings)
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            HorizontalPager(pagerState, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { page ->
                when (page) {
                    0 -> MainPage(vm, settings, state.favorites, state.recents, battery, onNavigate, { sheetApp = it })
                    1 -> WidgetsPage(settings, battery, storage, vm.overview, reminders, onNavigate)
                    else -> AppsPage(settings, state.folders, state.recents, onNavigate, { sheetApp = it }, { openFolder = it }, vm, { newFolder = true })
                }
            }
            if (pages > 1) PageIndicator(pagerState.currentPage, pages)
            Dock(state.dock, settings, vm, onNavigate, { sheetApp = it })
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    sheetApp?.let { app -> AppActionSheet(app, state, vm) { sheetApp = null } }
    openFolder?.let { f -> FolderDialog(state.folders.firstOrNull { it.id == f.id } ?: f, vm) { openFolder = null } }
    if (newFolder) NameDialog("New folder", "", "Create", { newFolder = false }) { vm.createFolder(it, null); newFolder = false }
    if (showEditor) {
        ModalBottomSheet(onDismissRequest = { showEditor = false }, containerColor = p.surface) {
            Column(Modifier.padding(horizontal = GbzSpacing.lg).padding(bottom = GbzSpacing.xxl).navigationBarsPadding()) {
                Text(stringRes("Home screen editor"), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                Spacer(Modifier.height(GbzSpacing.md))
                EditorRow(Icons.Rounded.Palette, "Personalization") { showEditor = false; onNavigate(Routes.studio()) }
                EditorRow(Icons.Rounded.Wallpaper, "Wallpaper") { showEditor = false; onNavigate(Routes.studio("wallpaper")) }
                EditorRow(Icons.Rounded.Widgets, "Widgets & pages") { showEditor = false; onNavigate(Routes.studio("home")) }
                EditorRow(Icons.Rounded.CreateNewFolder, "New folder") { showEditor = false; newFolder = true }
                EditorRow(Icons.Rounded.Gesture, "Gestures") { showEditor = false; onNavigate(Routes.studio("gestures")) }
                EditorRow(Icons.Rounded.Tune, "Control center") { showEditor = false; onNavigate(Routes.CONTROL) }
            }
        }
    }
}

@Composable
private fun stringRes(s: String) = s

@Composable
private fun EditorRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    val p = LocalGbz.current
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).bounceClick(onClick).padding(horizontal = GbzSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.highlight)
        Spacer(Modifier.width(GbzSpacing.lg))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary)
    }
}

private fun greeting(name: String): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val part = when (h) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..21 -> "Good evening"; else -> "Good night" }
    return if (name.isBlank()) part else "$part, $name"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppGrid(apps: List<AppInfo>, settings: GbzSettings, onLaunch: (AppInfo) -> Unit, onMenu: (AppInfo) -> Unit) {
    val cols = settings.gridColumns
    apps.chunked(cols).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = GbzSpacing.xs)) {
            row.forEach { app ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AppTile(app, GbzIconSize.app * settings.iconScale, settings.showLabels, { onLaunch(app) }, { onMenu(app) }, onWallpaper = true)
                }
            }
            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun MainPage(
    vm: LauncherViewModel, settings: GbzSettings, favorites: List<AppInfo>, recents: List<AppInfo>,
    battery: com.gbz.os.core.platform.BatteryState?, onNavigate: (String) -> Unit, onMenu: (AppInfo) -> Unit,
) {
    val p = LocalGbz.current
    val white = if (p.isLight) p.textPrimary else Color.White
    val w = settings.widgets
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = GbzSpacing.xl).padding(top = GbzSpacing.lg)) {
        if (WidgetIds.CLOCK in w) ClockWidget(settings, battery)
        Spacer(Modifier.height(GbzSpacing.lg))
        Text(greeting(settings.userName), style = MaterialTheme.typography.titleMedium, color = white.copy(alpha = 0.9f))
        Spacer(Modifier.height(GbzSpacing.md))
        if (WidgetIds.SEARCH in w) {
            SearchWidget(onSearch = { onNavigate(Routes.SEARCH) }, onVoice = { onNavigate(Routes.ASSISTANT) })
            Spacer(Modifier.height(GbzSpacing.xl))
        }
        if (WidgetIds.FAVORITES in w) {
            if (favorites.isEmpty()) {
                GlassPanel(Modifier.fillMaxWidth(), onClick = { onNavigate(Routes.DRAWER) }, onClickLabel = "Open all apps") {
                    Column {
                        Text("No favorites yet", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text("Open All apps, long-press an app and choose “Add to favorites”.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    }
                }
            } else {
                AppGrid(favorites.take(12), settings, vm::launch, onMenu)
            }
        }
        if (recents.isNotEmpty()) {
            Spacer(Modifier.height(GbzSpacing.lg))
            Text("Suggested", style = MaterialTheme.typography.labelMedium, color = white.copy(alpha = 0.75f))
            Spacer(Modifier.height(GbzSpacing.xs))
            Row(Modifier.fillMaxWidth()) {
                recents.take(settings.gridColumns).forEach { app ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        AppTile(app, GbzIconSize.app * settings.iconScale * 0.85f, settings.showLabels, { vm.launch(app) }, { onMenu(app) }, onWallpaper = true)
                    }
                }
                repeat((settings.gridColumns - recents.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(GbzSpacing.lg))
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalGbz.current
    GlassPanel(modifier, onClick = onClick, contentPadding = GbzSpacing.md) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = p.highlight, modifier = Modifier.size(GbzIconSize.md))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = p.textPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun WidgetsPage(
    settings: GbzSettings, battery: com.gbz.os.core.platform.BatteryState?, storage: com.gbz.os.core.platform.StorageState?,
    overview: com.gbz.os.core.platform.DeviceOverview, reminders: List<com.gbz.os.core.database.ReminderEntity>, onNavigate: (String) -> Unit,
) {
    val w = settings.widgets
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = GbzSpacing.xl).padding(top = GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
            QuickAction(Icons.Rounded.AutoAwesome, "GBZ AI", Modifier.weight(1f)) { onNavigate(Routes.ASSISTANT) }
            QuickAction(Icons.Rounded.Tune, "Control", Modifier.weight(1f)) { onNavigate(Routes.CONTROL) }
            QuickAction(Icons.Rounded.Dashboard, "Device", Modifier.weight(1f)) { onNavigate(Routes.DASHBOARD) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
            QuickAction(Icons.Rounded.StickyNote2, "Notes", Modifier.weight(1f)) { onNavigate(Routes.NOTES) }
            QuickAction(Icons.Rounded.Alarm, "Reminders", Modifier.weight(1f)) { onNavigate(Routes.REMINDERS) }
            QuickAction(Icons.Rounded.Timer, "Focus", Modifier.weight(1f)) { onNavigate(Routes.FOCUS) }
        }
        if (WidgetIds.BATTERY in w || WidgetIds.STORAGE in w) {
            Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
                if (WidgetIds.BATTERY in w) BatteryWidget(battery, Modifier.weight(1f)) { onNavigate(Routes.DASHBOARD) }
                if (WidgetIds.STORAGE in w) StorageWidget(storage, Modifier.weight(1f)) { onNavigate(Routes.DASHBOARD) }
            }
        }
        if (WidgetIds.DEVICE in w) DeviceWidget(overview) { onNavigate(Routes.DASHBOARD) }
        if (WidgetIds.REMINDERS in w) RemindersWidget(reminders) { onNavigate(Routes.REMINDERS) }
        Spacer(Modifier.height(GbzSpacing.lg))
    }
}

@Composable
private fun AppsPage(
    settings: GbzSettings, folders: List<FolderUi>, recents: List<AppInfo>, onNavigate: (String) -> Unit,
    onMenu: (AppInfo) -> Unit, onFolder: (FolderUi) -> Unit, vm: LauncherViewModel, onNewFolder: () -> Unit,
) {
    val p = LocalGbz.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = GbzSpacing.xl).padding(top = GbzSpacing.lg)) {
        Text("Folders", style = MaterialTheme.typography.titleLarge, color = if (p.isLight) p.textPrimary else Color.White)
        Spacer(Modifier.height(GbzSpacing.md))
        if (folders.isEmpty()) {
            EmptyState(Icons.Rounded.Folder, "No folders yet", "Group your apps into folders. Long-press an app and choose “Add to folder…”.", actionText = "Create folder", onAction = onNewFolder)
        } else {
            folders.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.md), modifier = Modifier.padding(bottom = GbzSpacing.md)) {
                    row.forEach { f ->
                        GlassPanel(Modifier.weight(1f), onClick = { onFolder(f) }, onClickLabel = "Open folder ${f.name}") {
                            Column {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    f.apps.take(4).forEach { AppIcon(it, 26.dp) }
                                    if (f.apps.isEmpty()) Icon(Icons.Rounded.Folder, null, tint = p.textSecondary)
                                }
                                Spacer(Modifier.height(GbzSpacing.sm))
                                Text(f.name, style = MaterialTheme.typography.titleSmall, color = p.textPrimary, maxLines = 1)
                                Text("${f.apps.size} apps", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            GhostButton("New folder", onNewFolder, icon = Icons.Rounded.Add)
        }
        Spacer(Modifier.height(GbzSpacing.xl))
        GhostButton("All apps", { onNavigate(Routes.DRAWER) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Apps)
        Spacer(Modifier.height(GbzSpacing.lg))
    }
}

@Composable
private fun PageIndicator(current: Int, count: Int) {
    val p = LocalGbz.current
    val motion = LocalMotion.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = GbzSpacing.sm).semantics { contentDescription = "Page ${current + 1} of $count" },
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 18.dp else 6.dp, tween(motion.duration(GbzMotion.NORMAL)), label = "dot")
            Box(
                Modifier.padding(horizontal = 3.dp).height(6.dp).width(width).clip(CircleShape)
                    .background(if (i == current) p.highlight else (if (p.isLight) p.textSecondary.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.4f))),
            )
        }
    }
}


@Composable
private fun Dock(dock: List<AppInfo>, settings: GbzSettings, vm: LauncherViewModel, onNavigate: (String) -> Unit, onMenu: (AppInfo) -> Unit) {
    val p = LocalGbz.current
    GlassPanel(
        Modifier.fillMaxWidth().padding(horizontal = GbzSpacing.lg, vertical = GbzSpacing.sm),
        shape = RoundedCornerShape(GbzRadius.xl),
        contentPadding = GbzSpacing.sm,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            dock.forEach { app ->
                AppTile(app, GbzIconSize.dock * settings.iconScale, false, { vm.launch(app) }, { onMenu(app) })
            }
            DockButton(Icons.Rounded.AutoAwesome, "GBZ AI", p.accent) { onNavigate(Routes.ASSISTANT) }
            DockButton(Icons.Rounded.Apps, "All apps", p.highlight) { onNavigate(Routes.DRAWER) }
        }
    }
}

@Composable
private fun DockButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    val p = LocalGbz.current
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(p.glass).bounceClick(onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(GbzIconSize.md)) }
}

