package com.gbz.os

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbz.os.core.database.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented tests – require an emulator/device (`./gradlew connectedDebugAndroidTest`). */
@RunWith(AndroidJUnit4::class)
class DatabaseInstrumentedTest {
    private lateinit var db: GbzDatabase

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, GbzDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    @Test fun notesPersistAndOrderPinnedFirst() = runBlocking {
        db.noteDao().upsert(NoteEntity(title = "a", body = "x", updatedAt = 1))
        db.noteDao().upsert(NoteEntity(title = "b", body = "y", pinned = true, updatedAt = 0))
        assertEquals(listOf("b", "a"), db.noteDao().observeAll().first().map { it.title })
    }

    @Test fun favoritesKeepAreaAndPosition() = runBlocking {
        db.favoriteDao().upsert(FavoriteAppEntity("com.a", "dock", 1))
        db.favoriteDao().upsert(FavoriteAppEntity("com.b", "home", 0))
        assertEquals(1, db.favoriteDao().count("dock"))
        assertEquals(0, db.favoriteDao().maxPosition("home"))
    }

    @Test fun remindersSortedByDueTime() = runBlocking {
        db.reminderDao().upsert(ReminderEntity(title = "late", triggerAt = 200, createdAt = 0))
        db.reminderDao().upsert(ReminderEntity(title = "soon", triggerAt = 100, createdAt = 0))
        assertEquals(listOf("soon", "late"), db.reminderDao().getAll().map { it.title })
    }
}
