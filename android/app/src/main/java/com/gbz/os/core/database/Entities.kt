package com.gbz.os.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Home favourites (area = "home") and dock shortcuts (area = "dock"). One row per package. */
@Entity(tableName = "favorites")
data class FavoriteAppEntity(
    @PrimaryKey val packageName: String,
    val area: String,
    val position: Int,
)

@Entity(tableName = "hidden_apps")
data class HiddenAppEntity(@PrimaryKey val packageName: String)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val position: Int = 0,
)

@Entity(tableName = "folder_apps", primaryKeys = ["folderId", "packageName"])
data class FolderAppEntity(val folderId: Long, val packageName: String)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val pinned: Boolean = false,
    val updatedAt: Long,
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val triggerAt: Long,
    val done: Boolean = false,
    val createdAt: Long,
)

@Entity(tableName = "assistant_history")
data class AssistantHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" | "assistant"
    val text: String,
    val status: String, // result status for assistant rows
    val createdAt: Long,
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val usedAt: Long,
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val durationMin: Int,
    val completed: Boolean = false,
)

/** Launches made through GBZ OS (used for "recent" and suggestions; this is not system usage stats). */
@Entity(tableName = "app_launches")
data class AppLaunchEntity(
    @PrimaryKey val packageName: String,
    val lastLaunched: Long,
    val count: Int,
)

@Entity(tableName = "backup_metadata")
data class BackupMetadataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // "export" | "restore"
    val at: Long,
    val summary: String,
)
