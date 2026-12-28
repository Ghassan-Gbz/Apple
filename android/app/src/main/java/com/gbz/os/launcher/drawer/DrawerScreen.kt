package com.gbz.os.launcher.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbz.os.core.datastore.DrawerLayout
import com.gbz.os.core.datastore.GbzSettings
import com.gbz.os.core.datastore.K
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.platform.AppInfo
import com.gbz.os.launcher.LauncherViewModel
import com.gbz.os.launcher.shortcuts.AppActionSheet
import com.gbz.os.launcher.shortcuts.NameDialog

private const val F_ALL = "all"
private const val F_FAV = "fav"
private const val F_RECENT = "recent"
private const val F_HIDDEN = "hidden"

private fun letterOf(app: AppInfo): String {
    val c = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c.isLetter()) c.toString() else "#"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(vm: LauncherViewModel, settings: GbzSettings, onBack: () -> Unit) {
    val p = LocalGbz.current
    val container = LocalContainer.current
    val state by vm.ui.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(F_ALL) }
    var sheetApp by remember { mutableStateOf<AppInfo?>(null) }
    var newFolder by remember { mutableStateOf(false) }

    val shown: List<AppInfo> = remember(state, query, filter) {
        val base = when {
            filter == F_FAV -> state.favorites
            filter == F_RECENT -> state.recents
            filter == F_HIDDEN -> state.hiddenApps
            filter.startsWith("f:") -> state.folders.firstOrNull { it.id.toString() == filter.removePrefix("f:") }?.apps ?: emptyList()
            else -> state.allApps
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) base else base.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }
    val sorted = remember(shown, filter, query) {
        if (filter == F_RECENT && query.isBlank()) shown else shown.sortedBy { it.label.lowercase() }
    }
    val grouped = remember(sorted, filter, query) { if (filter == F_RECENT || query.isNotBlank()) null else sorted.groupBy(::letterOf).toSortedMap() }

    GbzScreen(
        title = "All apps (${state.allApps.size})",
        onBack = onBack,
        actions = {
            IconButton(onClick = { container.settings.put(K.drawerLayout, if (settings.drawerLayout == DrawerLayout.GRID) "LIST" else "GRID") }) {
                Icon(
                    if (settings.drawerLayout == DrawerLayout.GRID) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (settings.drawerLayout == DrawerLayout.GRID) "Switch to list layout" else "Switch to grid layout",
                    tint = p.textPrimary,
                )
            }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            GbzTextField(
                query, { query = it }, "Search apps by name or package", Modifier.padding(horizontal = GbzSpacing.lg),
                leadingIcon = Icons.Rounded.Search,
            )
            LazyRow(contentPadding = PaddingValues(horizontal = GbzSpacing.lg, vertical = GbzSpacing.sm), horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
                item { GbzChip("All", filter == F_ALL, { filter = F_ALL }) }
                item { GbzChip("Favorites", filter == F_FAV, { filter = F_FAV }, icon = Icons.Rounded.Star) }
                item { GbzChip("Recent", filter == F_RECENT, { filter = F_RECENT }, icon = Icons.Rounded.History) }
                items(state.folders, key = { it.id }) { f -> GbzChip(f.name, filter == "f:${f.id}", { filter = "f:${f.id}" }, icon = Icons.Rounded.Folder) }
                item { GbzChip("Hidden (${state.hiddenApps.size})", filter == F_HIDDEN, { filter = F_HIDDEN }, icon = Icons.Rounded.VisibilityOff) }
                item { GbzChip("New folder", false, { newFolder = true }, icon = Icons.Rounded.Add) }
            }
            when {
                state.loading -> LoadingState("Reading installed apps…")
                state.error != null -> ErrorState(state.error.orEmpty(), vm::refreshApps)
                shown.isEmpty() -> EmptyState(
                    Icons.Rounded.Apps,
                    if (query.isNotBlank()) "No matching apps" else "Nothing here yet",
                    when {
                        query.isNotBlank() -> "Try a different name."
                        filter == F_FAV -> "Long-press an app and choose “Add to favorites”."
                        filter == F_RECENT -> "Apps you open through GBZ OS appear here."
                        filter == F_HIDDEN -> "Apps you hide from the drawer appear here so you can bring them back."
                        filter.startsWith("f:") -> "Long-press an app and choose “Add to folder…”."
                        else -> "No launchable apps were found."
                    },
                )
                settings.drawerLayout == DrawerLayout.GRID -> LazyVerticalGrid(
                    columns = GridCells.Fixed(settings.gridColumns),
                    contentPadding = PaddingValues(horizontal = GbzSpacing.md, vertical = GbzSpacing.sm),
                ) {
                    if (grouped != null) {
                        grouped.forEach { (letter, apps) ->
                            item(key = "h$letter", span = { GridItemSpan(maxLineSpan) }) { LetterHeader(letter) }
                            items(apps, key = { it.key }) { app ->
                                Box(Modifier.padding(vertical = GbzSpacing.xs), contentAlignment = Alignment.Center) {
                                    AppTile(app, GbzIconSize.app * settings.iconScale, settings.showLabels, { vm.launch(app) }, { sheetApp = app })
                                }
                            }
                        }
                    } else {
                        items(sorted, key = { it.key }) { app ->
                            Box(Modifier.padding(vertical = GbzSpacing.xs), contentAlignment = Alignment.Center) {
                                AppTile(app, GbzIconSize.app * settings.iconScale, settings.showLabels, { vm.launch(app) }, { sheetApp = app })
                            }
                        }
                    }
                }
                else -> LazyColumn(contentPadding = PaddingValues(horizontal = GbzSpacing.lg, vertical = GbzSpacing.sm)) {
                    if (grouped != null) {
                        grouped.forEach { (letter, apps) ->
                            item(key = "h$letter") { LetterHeader(letter) }
                            items(apps, key = { it.key }) { app -> AppRow(app, { vm.launch(app) }, { sheetApp = app }) }
                        }
                    } else {
                        items(sorted, key = { it.key }) { app -> AppRow(app, { vm.launch(app) }, { sheetApp = app }) }
                    }
                }
            }
        }
    }
    sheetApp?.let { AppActionSheet(it, state, vm) { sheetApp = null } }
    if (newFolder) NameDialog("New folder", "", "Create", { newFolder = false }) { vm.createFolder(it, null); newFolder = false }
}

@Composable
private fun LetterHeader(letter: String) {
    Text(letter, style = MaterialTheme.typography.labelLarge, color = LocalGbz.current.highlight, modifier = Modifier.padding(start = GbzSpacing.sm, top = GbzSpacing.md, bottom = GbzSpacing.xs))
}

@Composable
private fun AppRow(app: AppInfo, onClick: () -> Unit, onLong: () -> Unit) {
    val p = LocalGbz.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).bounceClick(onClick, onLong).padding(GbzSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app, 44.dp)
        Spacer(Modifier.width(GbzSpacing.lg))
        Column {
            Text(app.label, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary, maxLines = 1)
            Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, maxLines = 1)
        }
    }
}
