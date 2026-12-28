package com.gbz.os.launcher.shortcuts

import androidx.room.withTransaction
import com.gbz.os.core.database.*
import kotlinx.coroutines.flow.first

/** Favorites, dock, hidden apps, folders and launch history. Removing a shortcut never uninstalls an app. */
class ShortcutRepository(private val db: GbzDatabase) {
    private val fav = db.favoriteDao()

    val favorites = fav.observeAll()
    val hidden = db.hiddenAppDao().observeAll()
    val folders = db.folderDao().observeFolders()
    val members = db.folderDao().observeMembers()
    val recents = db.appLaunchDao().observeRecent(12)

    suspend fun isFavorite(pkg: String): Boolean = fav.getAll().any { it.packageName == pkg && it.area == AREA_HOME }

    /** Returns true if the app is now a favorite. */
    suspend fun toggleFavorite(pkg: String): Boolean = db.withTransaction {
        val existing = fav.getAll().firstOrNull { it.packageName == pkg }
        if (existing != null && existing.area == AREA_HOME) {
            fav.delete(pkg); false
        } else {
            fav.upsert(FavoriteAppEntity(pkg, AREA_HOME, fav.maxPosition(AREA_HOME) + 1)); true
        }
    }

    /** Returns false when the dock is full. */
    suspend fun setDock(pkg: String, inDock: Boolean): Boolean = db.withTransaction {
        if (inDock) {
            val existing = fav.getAll().firstOrNull { it.packageName == pkg }
            if (existing?.area == AREA_DOCK) return@withTransaction true
            if (fav.count(AREA_DOCK) >= DOCK_MAX) return@withTransaction false
            fav.upsert(FavoriteAppEntity(pkg, AREA_DOCK, fav.maxPosition(AREA_DOCK) + 1))
        } else {
            val existing = fav.getAll().firstOrNull { it.packageName == pkg }
            if (existing?.area == AREA_DOCK) fav.delete(pkg)
        }
        true
    }

    suspend fun move(pkg: String, delta: Int) = db.withTransaction {
        val all = fav.getAll()
        val item = all.firstOrNull { it.packageName == pkg } ?: return@withTransaction
        val list = all.filter { it.area == item.area }.sortedBy { it.position }.toMutableList()
        val idx = list.indexOfFirst { it.packageName == pkg }
        val target = idx + delta
        if (idx < 0 || target !in list.indices) return@withTransaction
        val moved = list.removeAt(idx)
        list.add(target, moved)
        fav.upsertAll(list.mapIndexed { i, e -> e.copy(position = i) })
    }

    suspend fun removeShortcut(pkg: String) = fav.delete(pkg)

    suspend fun setHidden(pkg: String, hidden: Boolean) {
        val dao = db.hiddenAppDao()
        if (hidden) {
            db.withTransaction { dao.insert(HiddenAppEntity(pkg)); fav.delete(pkg) }
        } else dao.delete(pkg)
    }

    suspend fun createFolder(name: String): Long {
        val dao = db.folderDao()
        return dao.insertFolder(FolderEntity(name = name.trim().ifBlank { "Folder" }, position = dao.getFolders().size))
    }

    suspend fun renameFolder(id: Long, name: String) {
        if (name.isNotBlank()) db.folderDao().rename(id, name.trim())
    }

    suspend fun deleteFolder(id: Long) = db.withTransaction {
        db.folderDao().deleteMembersOf(id)
        db.folderDao().deleteFolder(id)
    }

    suspend fun addToFolder(folderId: Long, pkg: String) = db.folderDao().addMember(FolderAppEntity(folderId, pkg))
    suspend fun removeFromFolder(folderId: Long, pkg: String) = db.folderDao().removeMember(folderId, pkg)

    suspend fun recordLaunch(pkg: String) {
        val dao = db.appLaunchDao()
        val old = dao.get(pkg)
        dao.upsert(AppLaunchEntity(pkg, System.currentTimeMillis(), (old?.count ?: 0) + 1))
    }

    suspend fun lastLaunchedPackage(): String? =
        db.appLaunchDao().observeRecent(1).first().firstOrNull()?.packageName

    suspend fun favoriteList(): List<FavoriteAppEntity> = fav.getAll()

    suspend fun seedDock(packages: List<String>) = db.withTransaction {
        if (fav.count(AREA_DOCK) > 0) return@withTransaction
        packages.distinct().take(DOCK_MAX).forEachIndexed { i, p -> fav.upsert(FavoriteAppEntity(p, AREA_DOCK, i)) }
    }

    suspend fun clearHistory() = db.appLaunchDao().clear()

    companion object {
        const val AREA_HOME = "home"
        const val AREA_DOCK = "dock"
        const val DOCK_MAX = 4
    }
}
