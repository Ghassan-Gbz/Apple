package com.gbz.os.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        FavoriteAppEntity::class, HiddenAppEntity::class, FolderEntity::class, FolderAppEntity::class,
        NoteEntity::class, ReminderEntity::class, AssistantHistoryEntity::class, SearchHistoryEntity::class,
        FocusSessionEntity::class, AppLaunchEntity::class, BackupMetadataEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class GbzDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun hiddenAppDao(): HiddenAppDao
    abstract fun folderDao(): FolderDao
    abstract fun noteDao(): NoteDao
    abstract fun reminderDao(): ReminderDao
    abstract fun assistantHistoryDao(): AssistantHistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun focusDao(): FocusDao
    abstract fun appLaunchDao(): AppLaunchDao
    abstract fun backupMetadataDao(): BackupMetadataDao

    companion object {
        const val NAME = "gbz_os.db"

        /**
         * Add explicit Migration objects here when the schema version is raised.
         * Destructive migration is deliberately NOT enabled so user data is never silently wiped.
         */
        val MIGRATIONS: Array<Migration> = emptyArray()

        fun build(context: Context): GbzDatabase =
            Room.databaseBuilder(context.applicationContext, GbzDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
