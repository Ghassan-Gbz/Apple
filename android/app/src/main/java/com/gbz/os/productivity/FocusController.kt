package com.gbz.os.productivity

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.gbz.os.GbzApp
import com.gbz.os.core.database.FocusDao
import com.gbz.os.core.database.FocusSessionEntity
import com.gbz.os.core.datastore.K
import com.gbz.os.core.datastore.SettingsRepository
import com.gbz.os.core.platform.NotificationHelper
import java.util.concurrent.TimeUnit

/**
 * GBZ-local focus timer. It tracks sessions and notifies on completion.
 * It does NOT block other apps – Android does not let a launcher do that.
 */
class FocusController(
    private val context: Context,
    private val dao: FocusDao,
    private val settings: SettingsRepository,
) {
    val sessions = dao.observeRecent(20)

    suspend fun start(minutes: Int) {
        val now = System.currentTimeMillis()
        val id = dao.insert(FocusSessionEntity(startedAt = now, durationMin = minutes))
        val endsAt = now + minutes * 60_000L
        settings.edit {
            it[K.focusEndsAt] = endsAt
            it[K.focusSessionId] = id
            it[K.focusMinutes] = minutes
        }
        runCatching {
            val req = OneTimeWorkRequestBuilder<FocusWorker>()
                .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES)
                .setInputData(workDataOf(FocusWorker.KEY_ID to id, FocusWorker.KEY_MIN to minutes))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("focus_timer", ExistingWorkPolicy.REPLACE, req)
        }
    }

    suspend fun cancel() {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork("focus_timer") }
        settings.edit { it[K.focusEndsAt] = 0L; it[K.focusSessionId] = 0L }
    }

    /** Called from the UI when the countdown reaches zero while the app is open. */
    suspend fun completeIfDue() {
        val s = settings.current()
        if (s.focusSessionId != 0L && s.focusEndsAt in 1..System.currentTimeMillis()) {
            dao.markCompleted(s.focusSessionId)
            settings.edit { it[K.focusEndsAt] = 0L; it[K.focusSessionId] = 0L }
        }
    }

    suspend fun clearHistory() = dao.clear()
}

class FocusWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1L)
        val minutes = inputData.getInt(KEY_MIN, 0)
        val c = (applicationContext as GbzApp).container
        if (id >= 0) {
            c.db.focusDao().markCompleted(id)
            if (c.settings.current().focusSessionId == id) {
                c.settings.edit { it[K.focusEndsAt] = 0L; it[K.focusSessionId] = 0L }
            }
        }
        NotificationHelper.notify(applicationContext, NotificationHelper.CHANNEL_FOCUS, 20_000, "Focus session complete", "You focused for $minutes minutes. Nice work.")
        return Result.success()
    }

    companion object {
        const val KEY_ID = "focus_id"
        const val KEY_MIN = "focus_min"
    }
}
