package com.gbz.os.launcher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gbz.os.core.database.ReminderEntity
import com.gbz.os.core.platform.BatteryState
import com.gbz.os.core.platform.DeviceOverview
import com.gbz.os.core.platform.StorageState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import com.gbz.os.AppContainer
import com.gbz.os.core.database.FavoriteAppEntity
import com.gbz.os.core.database.FolderAppEntity
import com.gbz.os.core.database.FolderEntity
import com.gbz.os.core.database.HiddenAppEntity
import com.gbz.os.core.platform.ActionResult
import com.gbz.os.core.platform.AppInfo
import com.gbz.os.launcher.shortcuts.ShortcutRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FolderUi(val id: Long, val name: String, val apps: List<AppInfo>)

data class LauncherUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val allApps: List<AppInfo> = emptyList(),
    val hiddenApps: List<AppInfo> = emptyList(),
    val dock: List<AppInfo> = emptyList(),
    val favorites: List<AppInfo> = emptyList(),
    val folders: List<FolderUi> = emptyList(),
    val recents: List<AppInfo> = emptyList(),
) {
    fun isFavorite(pkg: String) = favorites.any { it.packageName == pkg }
    fun isInDock(pkg: String) = dock.any { it.packageName == pkg }
    fun isHidden(pkg: String) = hiddenApps.any { it.packageName == pkg }
    fun foldersOf(pkg: String) = folders.filter { f -> f.apps.any { it.packageName == pkg } }
}

private data class Persisted(
    val favorites: List<FavoriteAppEntity>,
    val hidden: List<HiddenAppEntity>,
    val folders: List<FolderEntity>,
    val members: List<FolderAppEntity>,
    val recents: List<String>,
)

class LauncherViewModel(private val c: AppContainer) : ViewModel() {

    private val persisted = combine(
        c.shortcuts.favorites.catch { emit(emptyList()) },
        c.shortcuts.hidden.catch { emit(emptyList()) },
        c.shortcuts.folders.catch { emit(emptyList()) },
        c.shortcuts.members.catch { emit(emptyList()) },
        c.shortcuts.recents.catch { emit(emptyList()) },
    ) { f, h, fo, m, r -> Persisted(f, h, fo, m, r.map { it.packageName }) }

    val ui: StateFlow<LauncherUiState> = combine(c.apps.apps, c.apps.loaded, c.apps.error, persisted) { apps, loaded, error, p ->
        try {
            val byPkg = apps.groupBy { it.packageName }.mapValues { it.value.first() }
            val hiddenSet = p.hidden.map { it.packageName }.toSet()
            LauncherUiState(
                loading = !loaded,
                error = error?.takeIf { apps.isEmpty() },
                allApps = apps.filter { it.packageName !in hiddenSet },
                hiddenApps = apps.filter { it.packageName in hiddenSet }.distinctBy { it.packageName },
                dock = p.favorites.filter { it.area == ShortcutRepository.AREA_DOCK }.sortedBy { it.position }.mapNotNull { byPkg[it.packageName] },
                favorites = p.favorites.filter { it.area == ShortcutRepository.AREA_HOME }.sortedBy { it.position }.mapNotNull { byPkg[it.packageName] },
                folders = p.folders.map { f -> FolderUi(f.id, f.name, p.members.filter { it.folderId == f.id }.mapNotNull { byPkg[it.packageName] }) },
                recents = p.recents.mapNotNull { byPkg[it] }.filter { it.packageName !in hiddenSet }.take(6),
            )
        } catch (e: Exception) {
            LauncherUiState(loading = false, error = "Could not prepare your apps.")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LauncherUiState())

    val battery: StateFlow<BatteryState?> = c.battery
    val overview: DeviceOverview = c.device.overview()

    val reminders: StateFlow<List<ReminderEntity>> = c.reminders.reminders
        .catch { emit(emptyList()) }
        .map { list -> list.filter { !it.done }.take(3) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _storage = MutableStateFlow<StorageState?>(null)
    val storage: StateFlow<StorageState?> = _storage

    fun refreshStorage() {
        viewModelScope.launch(Dispatchers.IO) { _storage.value = c.device.storage() }
    }

    init { refreshStorage() }

    private fun say(msg: String) { c.messages.tryEmit(msg) }

    private fun io(block: suspend () -> Unit) {
        viewModelScope.launch {
            try { block() } catch (e: Exception) { say("That change couldn't be saved. Please try again.") }
        }
    }

    fun refreshApps() = c.apps.refresh()

    fun launch(app: AppInfo) {
        viewModelScope.launch {
            val r = c.apps.launch(app)
            if (r.isSuccess) runCatching { c.shortcuts.recordLaunch(app.packageName) } else say(r.text)
        }
    }

    fun launchPackage(pkg: String) { c.apps.find(pkg)?.let(::launch) ?: say("That app is no longer available.") }

    fun toggleFavorite(app: AppInfo) = io {
        val now = c.shortcuts.toggleFavorite(app.packageName)
        say(if (now) "${app.label} added to favorites" else "${app.label} removed from favorites")
    }

    fun toggleDock(app: AppInfo, inDock: Boolean) = io {
        val ok = c.shortcuts.setDock(app.packageName, inDock)
        say(if (!ok) "The dock is full (${ShortcutRepository.DOCK_MAX} apps). Remove one first." else if (inDock) "${app.label} added to dock" else "${app.label} removed from dock")
    }

    fun move(app: AppInfo, delta: Int) = io { c.shortcuts.move(app.packageName, delta) }

    fun removeShortcut(app: AppInfo) = io {
        c.shortcuts.removeShortcut(app.packageName)
        say("Shortcut removed. ${app.label} is still installed.")
    }

    fun setHidden(app: AppInfo, hidden: Boolean) = io {
        c.shortcuts.setHidden(app.packageName, hidden)
        say(if (hidden) "${app.label} hidden from the GBZ drawer" else "${app.label} is visible again")
    }

    fun createFolder(name: String, firstApp: AppInfo?) = io {
        val id = c.shortcuts.createFolder(name)
        if (firstApp != null) c.shortcuts.addToFolder(id, firstApp.packageName)
    }

    fun addToFolder(folderId: Long, app: AppInfo) = io { c.shortcuts.addToFolder(folderId, app.packageName); say("Added ${app.label} to folder") }
    fun removeFromFolder(folderId: Long, app: AppInfo) = io { c.shortcuts.removeFromFolder(folderId, app.packageName) }
    fun renameFolder(id: Long, name: String) = io { c.shortcuts.renameFolder(id, name) }
    fun deleteFolder(id: Long) = io { c.shortcuts.deleteFolder(id) }

    fun appInfo(app: AppInfo) { report(c.system.openAppInfo(app.packageName)) }

    /** Starts Android's own confirmation dialog – nothing is removed until the user confirms there. */
    fun uninstall(app: AppInfo) { report(c.system.requestUninstall(app.packageName)) }

    private fun report(r: ActionResult) { if (!r.isSuccess) say(r.text) }
}
