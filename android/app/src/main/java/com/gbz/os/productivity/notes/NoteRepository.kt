package com.gbz.os.productivity.notes

import com.gbz.os.core.database.NoteDao
import com.gbz.os.core.database.NoteEntity
import kotlinx.coroutines.flow.Flow

class NoteRepository(private val dao: NoteDao) {
    val notes: Flow<List<NoteEntity>> = dao.observeAll()

    suspend fun save(id: Long, title: String, body: String, pinned: Boolean): Long =
        dao.upsert(NoteEntity(id = id, title = title.trim(), body = body.trim(), pinned = pinned, updatedAt = System.currentTimeMillis()))

    suspend fun quickSave(text: String): Long {
        val clean = text.trim()
        val title = clean.lineSequence().first().take(40)
        return dao.upsert(NoteEntity(title = title, body = clean, updatedAt = System.currentTimeMillis()))
    }

    suspend fun setPinned(note: NoteEntity, pinned: Boolean) {
        dao.upsert(note.copy(pinned = pinned, updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun snapshot(): List<NoteEntity> = dao.getAll()

    suspend fun search(query: String): List<NoteEntity> {
        val q = query.trim().lowercase()
        return dao.getAll().filter { q.isEmpty() || it.title.lowercase().contains(q) || it.body.lowercase().contains(q) }
    }
}
