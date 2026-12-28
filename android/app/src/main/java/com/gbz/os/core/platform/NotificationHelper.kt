package com.gbz.os.core.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gbz.os.R
import com.gbz.os.launcher.LauncherActivity

object NotificationHelper {
    const val CHANNEL_REMINDERS = "gbz_reminders"
    const val CHANNEL_FOCUS = "gbz_focus"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Local reminders you create in GBZ OS"
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_FOCUS, "Focus timer", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Notifies you when a focus session ends"
            },
        )
    }

    /** True only when Android will actually display notifications from GBZ OS. */
    fun canNotify(context: Context): Boolean {
        val permitted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Returns true if a notification was handed to Android. */
    fun notify(context: Context, channel: String, id: Int, title: String, text: String): Boolean {
        if (!canNotify(context)) return false
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, LauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_gbz)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(id, n)
            true
        } catch (e: SecurityException) {
            false
        }
    }
}
