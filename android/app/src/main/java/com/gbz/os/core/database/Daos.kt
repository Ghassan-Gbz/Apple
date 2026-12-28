package com.gbz.os.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY area, position")
    fun observeAll(): Flow<List<FavoriteAppEntity>>

    @Query("SELECT * FROM favorites ORDER BY area, position")
    suspend fun getAll(): List<FavoriteAppEntity>

    @Upsert
    suspend fun upsert(entity: FavoriteAppEntity)

    @Upsert
    suspend fun upsertAll(entities: List<FavoriteAppEntity>)

    @Query("DELETE FROM favorites WHERE packageName = :pkg")
    suspend fun delete(pkg: String)

    @Query("DELETE FROM favorites")
    suspend fun clear()

    @Query("SELECT COALESCE(MAX(position), -1) FROM favorites WHERE area = :area")
    suspend fun maxPosition(area: String): Int

    @Query("SELECT COUNT(*) FROM favorites WHERE area = :area")
    suspend fun count(area: String): Int
}

@Dao
interface HiddenAppDao {
    @Query("SELECT * FROM hidden_apps")
    fun observeAll(): Flow<List<HiddenAppEntity>>

    @Query("SELECT * FROM hidden_apps")
    suspend fun getAll(): List<HiddenAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HiddenAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<HiddenAppEntity>)

    @Query("DELETE FROM hidden_apps WHERE packageName = :pkg")
    suspend fun delete(pkg: String)

    @Query("DELETE FROM hidden_apps")
    suspend fun clear()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY position, id")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folder_apps")
    fun observeMembers(): Flow<List<FolderAppEntity>>

    @Query("SELECT * FROM folders ORDER BY position, id")
    suspend fun getFolders(): List<FolderEntity>

    @Query("SELECT * FROM folder_apps")
    suspend fun getMembers(): List<FolderAppEntity>

    @Insert
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: Long)

    @Query("DELETE FROM folder_apps WHERE folderId = :id")
    suspend fun deleteMembersOf(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMember(member: FolderAppEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembers(members: List<FolderAppEntity>)

    @Query("DELETE FROM folder_apps WHERE folderId = :id AND packageName = :pkg")
    suspend fun removeMember(id: Long, pkg: String)

    @Query("DELETE FROM folders")
    suspend fun clearFolders()

    @Query("DELETE FROM folder_apps")
    suspend fun clearMembers()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    suspend fun getAll(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: Long): NoteEntity?

    @Upsert
    suspend fun upsert(note: NoteEntity): Long

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun count(): Int

    @Query("DELETE FROM notes")
    suspend fun clear()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY done ASC, triggerAt ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY done ASC, triggerAt ASC")
    suspend fun getAll(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Long): ReminderEntity?

    @Upsert
    suspend fun upsert(reminder: ReminderEntity): Long

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM reminders")
    suspend fun count(): Int

    @Query("DELETE FROM reminders")
    suspend fun clear()
}

@Dao
interface AssistantHistoryDao {
    @Query("SELECT * FROM assistant_history ORDER BY id ASC")
    fun observeAll(): Flow<List<AssistantHistoryEntity>>

    @Query("SELECT * FROM assistant_history WHERE role = 'user' ORDER BY id DESC LIMIT :limit")
    suspend fun recentUserCommands(limit: Int): List<AssistantHistoryEntity>

    @Insert
    suspend fun insert(entity: AssistantHistoryEntity): Long

    @Query("DELETE FROM assistant_history")
    suspend fun clear()

    @Query("DELETE FROM assistant_history WHERE id NOT IN (SELECT id FROM assistant_history ORDER BY id DESC LIMIT :keep)")
    suspend fun trim(keep: Int)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY usedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clear()
}

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<FocusSessionEntity>>

    @Insert
    suspend fun insert(session: FocusSessionEntity): Long

    @Update
    suspend fun update(session: FocusSessionEntity)

    @Query("SELECT * FROM focus_sessions WHERE id = :id")
    suspend fun get(id: Long): FocusSessionEntity?

    @Query("UPDATE focus_sessions SET completed = 1 WHERE id = :id")
    suspend fun markCompleted(id: Long)

    @Query("DELETE FROM focus_sessions")
    suspend fun clear()
}

@Dao
interface AppLaunchDao {
    @Query("SELECT * FROM app_launches ORDER BY lastLaunched DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<AppLaunchEntity>>

    @Query("SELECT * FROM app_launches WHERE packageName = :pkg")
    suspend fun get(pkg: String): AppLaunchEntity?

    @Upsert
    suspend fun upsert(entity: AppLaunchEntity)

    @Query("DELETE FROM app_launches WHERE packageName = :pkg")
    suspend fun delete(pkg: String)

    @Query("DELETE FROM app_launches")
    suspend fun clear()
}

@Dao
interface BackupMetadataDao {
    @Insert
    suspend fun insert(entity: BackupMetadataEntity)

    @Query("SELECT * FROM backup_metadata ORDER BY at DESC LIMIT 1")
    fun observeLast(): Flow<BackupMetadataEntity?>
}
