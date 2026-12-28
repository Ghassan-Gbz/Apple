package com.gbz.os.productivity.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.gbz.os.GbzApp
import com.gbz.os.core.database.ReminderDao
import com.gbz.os.core.database.ReminderEntity
import com.gbz.os.core.platform.NotificationHelper
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

data class ReminderSaveResult(val id: Long, val scheduled: Boolean, val notificationsAllowed: Boolean)

class ReminderRepository(private val context: Context, private val dao: ReminderDao) {
    val reminders: Flow<List<ReminderEntity>> = dao.observeAll()

    suspend fun add(title: String, triggerAt: Long): ReminderSaveResult {
        val id = dao.upsert(ReminderEntity(title = title.trim().ifBlank { "Reminder" }, triggerAt = triggerAt, createdAt = System.currentTimeMillis()))
        val ok = schedule(id, triggerAt)
        return ReminderSaveResult(id, ok, NotificationHelper.canNotify(context))
    }

    suspend fun update(r: ReminderEntity): ReminderSaveResult {
        dao.upsert(r)
        val ok = if (r.done) { cancel(r.id); true } else schedule(r.id, r.triggerAt)
        return ReminderSaveResult(r.id, ok, NotificationHelper.canNotify(context))
    }

    suspend fun setDone(r: ReminderEntity, done: Boolean) {
        dao.upsert(r.copy(done = done))
        if (done) cancel(r.id) else schedule(r.id, r.triggerAt)
    }

    suspend fun delete(id: Long) {
        cancel(id)
        dao.delete(id)
    }

    suspend fun snapshot(): List<ReminderEntity> = dao.getAll()

    /** Re-enqueue every pending reminder (used after a restore). */
    suspend fun rescheduleAll() {
        dao.getAll().filter { !it.done }.forEach { schedule(it.id, it.triggerAt) }
    }

    fun schedule(id: Long, triggerAt: Long): Boolean = try {
        val delay = (triggerAt - System.currentTimeMillis()).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_ID to id))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("reminder_$id", ExistingWorkPolicy.REPLACE, request)
        true
    } catch (e: Exception) {
        false
    }

    fun cancel(id: Long) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork("reminder_$id") }
    }
}

/** Delivers a reminder through a local notification. WorkManager keeps this efficient and survives reboots. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1L)
        if (id < 0) return Result.success()
        val container = (applicationContext as GbzApp).container
        val r = container.db.reminderDao().get(id) ?: return Result.success()
        if (r.done) return Result.success()
        NotificationHelper.notify(applicationContext, NotificationHelper.CHANNEL_REMINDERS, 10_000 + id.toInt(), "Reminder", r.title)
        return Result.success()
    }

    companion object {
        const val KEY_ID = "reminder_id"
    }
}
