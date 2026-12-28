package com.gbz.os.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.gbz.os.core.database.*
import com.gbz.os.core.datastore.SettingsRepository
import com.gbz.os.productivity.reminders.ReminderRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads/writes backups through the Storage Access Framework only (user-chosen document URIs). */
class BackupRepository(
    private val context: Context,
    private val db: GbzDatabase,
    private val settings: SettingsRepository,
    private val reminders: ReminderRepository,
    private val versionName: String,
) {
    suspend fun buildBackup(includeNotes: Boolean, includeReminders: Boolean, password: CharArray?): String {
        val folderDao = db.folderDao()
        val members = folderDao.getMembers()
        val payload = BackupPayload(
            settings = settings.exportJson(),
            favorites = db.favoriteDao().getAll().map { BackupFavorite(it.packageName, it.area, it.position) },
            hidden = db.hiddenAppDao().getAll().map { it.packageName },
            folders = folderDao.getFolders().map { f -> BackupFolder(f.name, members.filter { it.folderId == f.id }.map { it.packageName }) },
            notes = if (includeNotes) db.noteDao().getAll().map { BackupNote(it.title, it.body, it.pinned, it.updatedAt) } else null,
            reminders = if (includeReminders) db.reminderDao().getAll().map { BackupReminder(it.title, it.triggerAt, it.done) } else null,
            createdAt = System.currentTimeMillis(),
            appVersion = versionName,
        )
        val json = BackupCodec.encode(payload)
        return if (password != null && password.isNotEmpty()) BackupCodec.encrypt(json, password) else json
    }

    suspend fun writeTo(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("Could not open the destination file.")
        out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        db.backupMetadataDao().insert(BackupMetadataEntity(kind = "export", at = System.currentTimeMillis(), summary = "Exported backup"))
    }

    suspend fun readFrom(uri: Uri): String = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: error("Could not open the selected file.")
        input.use {
            val bytes = it.readNBytesLimited(MAX_BYTES + 1)
            if (bytes.size > MAX_BYTES) error("That file is too large to be a GBZ OS backup.")
            String(bytes, Charsets.UTF_8)
        }
    }

    /** Applies a validated payload. Layout/settings are replaced; notes and reminders are merged without duplicates. */
    suspend fun restore(p: BackupPayload): String {
        var addedNotes = 0
        var addedReminders = 0
        db.withTransaction {
            val fav = db.favoriteDao()
            fav.clear()
            fav.upsertAll(p.favorites.map { FavoriteAppEntity(it.packageName, it.area, it.position) })
            db.hiddenAppDao().clear()
            db.hiddenAppDao().insertAll(p.hidden.map { HiddenAppEntity(it) })
            val fd = db.folderDao()
            fd.clearMembers(); fd.clearFolders()
            p.folders.forEachIndexed { i, f ->
                val id = fd.insertFolder(FolderEntity(name = f.name, position = i))
                fd.addMembers(f.apps.map { FolderAppEntity(id, it) })
            }
            p.notes?.let { list ->
                val existing = db.noteDao().getAll().map { it.title to it.body }.toSet()
                list.filter { (it.title to it.body) !in existing }.forEach {
                    db.noteDao().upsert(NoteEntity(title = it.title, body = it.body, pinned = it.pinned, updatedAt = it.updatedAt.takeIf { t -> t > 0 } ?: System.currentTimeMillis()))
                    addedNotes++
                }
            }
            p.reminders?.let { list ->
                val existing = db.reminderDao().getAll().map { it.title to it.triggerAt }.toSet()
                list.filter { (it.title to it.triggerAt) !in existing }.forEach {
                    db.reminderDao().upsert(ReminderEntity(title = it.title, triggerAt = it.triggerAt, done = it.done, createdAt = System.currentTimeMillis()))
                    addedReminders++
                }
            }
        }
        val applied = settings.importJson(p.settings)
        reminders.rescheduleAll()
        val summary = "Restored $applied settings, ${p.favorites.size} shortcuts, ${p.folders.size} folders" +
            (if (p.notes != null) ", $addedNotes new notes" else "") + (if (p.reminders != null) ", $addedReminders new reminders" else "")
        db.backupMetadataDao().insert(BackupMetadataEntity(kind = "restore", at = System.currentTimeMillis(), summary = summary))
        return summary + "."
    }

    private fun java.io.InputStream.readNBytesLimited(limit: Int): ByteArray {
        val buf = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (buf.size() < limit) {
            val n = read(chunk, 0, minOf(chunk.size, limit - buf.size()))
            if (n < 0) break
            buf.write(chunk, 0, n)
        }
        return buf.toByteArray()
    }

    companion object {
        const val MAX_BYTES = 8 * 1024 * 1024
    }
}
