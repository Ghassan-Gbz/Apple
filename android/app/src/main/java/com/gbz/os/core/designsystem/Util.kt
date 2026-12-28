package com.gbz.os.core.designsystem

import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Opens Android's notification settings page for GBZ OS. */
fun openAppNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
