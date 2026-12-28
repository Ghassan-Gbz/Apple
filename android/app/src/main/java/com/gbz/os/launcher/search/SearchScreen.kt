package com.gbz.os.launcher.search

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gbz.os.AppContainer
import com.gbz.os.assistant.commands.CommandCatalog
import com.gbz.os.core.database.SearchHistoryEntity
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.navigation.Routes
import com.gbz.os.launcher.LauncherViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class SearchViewModel(private val c: AppContainer) : ViewModel() {
    val query = MutableStateFlow("")

    private val gbzSettings = listOf(
        SearchItem("route:${Routes.studio("appearance")}", SearchKind.SETTING, "Themes & accent colour", "Personalization", "appearance theme dark light accent colour color midnight emerald crimson"),
        SearchItem("route:${Routes.studio("home")}", SearchKind.SETTING, "Home screen & widgets", "Personalization", "pages widgets clock layout dock"),
        SearchItem("route:${Routes.studio("wallpaper")}", SearchKind.SETTING, "Wallpaper", "Personalization", "background image blur dim aurora gradient"),
        SearchItem("route:${Routes.studio("animations")}", SearchKind.SETTING, "Animations & haptics", "Personalization", "motion reduced animation vibration"),
        SearchItem("route:${Routes.studio("gestures")}", SearchKind.SETTING, "Gestures", "Personalization", "swipe double tap long press"),
        SearchItem("route:${Routes.CONTROL}", SearchKind.SETTING, "Control center", "Brightness, volume, flashlight", "wifi bluetooth torch brightness"),
        SearchItem("route:${Routes.DASHBOARD}", SearchKind.SETTING, "Device dashboard", "Battery, storage, memory", "info specs"),
        SearchItem("route:${Routes.PRIVACY}", SearchKind.SETTING, "Privacy center", "Permissions explained", "microphone notifications permission"),
        SearchItem("route:${Routes.BACKUP}", SearchKind.SETTING, "Backup & restore", "Local JSON backup", "export import"),
        SearchItem("route:${Routes.ABOUT}", SearchKind.SETTING, "About GBZ OS", "Version and credits", "developer licenses"),
        SearchItem("route:${Routes.FOCUS}", SearchKind.SETTING, "Focus timer", "Sessions", "pomodoro"),
    )
    private val commands = CommandCatalog.all.map { SearchItem("cmd:${it.example}", SearchKind.COMMAND, it.example, it.description, it.category) }

    private val dynamic = combine(
        c.apps.apps, c.shortcuts.favorites.catch { emit(emptyList()) },
        c.notes.notes.catch { emit(emptyList()) }, c.reminders.reminders.catch { emit(emptyList()) },
        c.settingsState,
    ) { apps, favs, notes, rems, s ->
        val favPk = favs.map { it.packageName }.toSet()
        buildList {
            apps.forEach { a -> add(SearchItem("app:${a.packageName}", if (a.packageName in favPk) SearchKind.FAVORITE else SearchKind.APP, a.label, a.packageName)) }
            if (s?.searchNotes != false) notes.forEach { add(SearchItem("note:${it.id}", SearchKind.NOTE, it.title.ifBlank { it.body.take(30) }, it.body.take(60), it.body)) }
            rems.filter { !it.done }.forEach { add(SearchItem("rem:${it.id}", SearchKind.REMINDER, it.title, "Reminder")) }
        }
    }

    val results: StateFlow<List<SearchItem>> = combine(query, dynamic) { q, items -> LocalSearch.search(q, items + gbzSettings + commands) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<String>> = c.db.searchHistoryDao().observeRecent(8).catch { emit(emptyList()) }
        .map { l -> l.map { it.query } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun remember(q: String) {
        viewModelScope.launch {
            if (q.isNotBlank() && c.settings.current().searchHistoryEnabled) runCatching { c.db.searchHistoryDao().insert(SearchHistoryEntity(q.trim(), System.currentTimeMillis())) }
        }
    }
    fun clearHistory() { viewModelScope.launch { runCatching { c.db.searchHistoryDao().clear() } } }
}

@Composable
fun SearchScreen(launcher: LauncherViewModel, onBack: () -> Unit, onNavigate: (String) -> Unit, onAssistant: (String) -> Unit) {
    val p = LocalGbz.current
    val vm = gbzViewModel { SearchViewModel(it) }
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun open(item: SearchItem) {
        vm.remember(query.ifBlank { item.title })
        val id = item.id
        when {
            id.startsWith("app:") -> launcher.launchPackage(id.removePrefix("app:"))
            id.startsWith("route:") -> onNavigate(id.removePrefix("route:"))
            id.startsWith("cmd:") -> onAssistant(id.removePrefix("cmd:"))
            id.startsWith("note:") -> onNavigate(Routes.NOTES)
            id.startsWith("rem:") -> onNavigate(Routes.REMINDERS)
        }
    }

    GbzScreen(title = "Search", onBack = onBack) {
        Column(Modifier.fillMaxSize()) {
            GbzTextField(
                query, { vm.query.value = it }, "Search apps, settings, notes…",
                Modifier.padding(horizontal = GbzSpacing.lg).focusRequester(focus),
                leadingIcon = Icons.Rounded.Search, imeAction = ImeAction.Search,
                onImeAction = { results.firstOrNull { it.kind == SearchKind.APP || it.kind == SearchKind.FAVORITE }?.let(::open) },
            )
            if (query.isBlank()) {
                if (history.isEmpty()) {
                    EmptyState(Icons.Rounded.Search, "Search everything locally", "Apps, GBZ settings, commands, notes and reminders. Nothing leaves your phone.")
                } else {
                    Row(Modifier.fillMaxWidth().padding(horizontal = GbzSpacing.lg, vertical = GbzSpacing.md), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent searches", style = MaterialTheme.typography.titleSmall, color = p.textSecondary)
                        TextButton(onClick = vm::clearHistory) { Text("Clear history", color = p.accent) }
                    }
                    LazyColumn(contentPadding = PaddingValues(horizontal = GbzSpacing.lg)) {
                        items(history) { h ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).bounceClick({ vm.query.value = h }).padding(GbzSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.History, null, tint = p.textSecondary)
                                Spacer(Modifier.width(GbzSpacing.md))
                                Text(h, color = p.textPrimary)
                            }
                        }
                    }
                }
            } else if (results.isEmpty()) {
                EmptyState(Icons.Rounded.SearchOff, "No results", "Nothing matches “$query”. Try another word, or ask GBZ AI.", actionText = "Ask GBZ AI", onAction = { onAssistant(query) })
            } else {
                LazyColumn(contentPadding = PaddingValues(horizontal = GbzSpacing.lg, vertical = GbzSpacing.sm)) {
                    var last: SearchKind? = null
                    results.forEach { item ->
                        if (item.kind != last) { last = item.kind; item(key = "h-${item.kind}") { SectionHeader(item.kind.label) } }
                        item(key = item.id + item.kind) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).bounceClick({ open(item) }).padding(GbzSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                val app = if (item.id.startsWith("app:")) launcher.ui.value.allApps.firstOrNull { it.packageName == item.id.removePrefix("app:") } else null
                                if (app != null) AppIcon(app, 40.dp) else Icon(
                                    when (item.kind) {
                                        SearchKind.SETTING -> Icons.Rounded.Settings; SearchKind.COMMAND -> Icons.Rounded.AutoAwesome
                                        SearchKind.NOTE -> Icons.Rounded.StickyNote2; SearchKind.REMINDER -> Icons.Rounded.Alarm; else -> Icons.Rounded.Apps
                                    }, null, tint = p.highlight, modifier = Modifier.size(40.dp).padding(8.dp),
                                )
                                Spacer(Modifier.width(GbzSpacing.md))
                                Column {
                                    Text(item.title, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary, maxLines = 1)
                                    if (item.subtitle.isNotBlank()) Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
