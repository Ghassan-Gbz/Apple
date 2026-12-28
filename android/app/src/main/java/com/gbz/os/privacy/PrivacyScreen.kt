package com.gbz.os.privacy

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.platform.NotificationHelper
import com.gbz.os.core.platform.PermState
import com.gbz.os.core.platform.PermissionInterpreter

private data class PermRow(val title: String, val why: String, val state: PermState?, val statusText: String, val actionLabel: String?, val action: (() -> Unit)?)

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val p = LocalGbz.current
    val context = LocalContext.current
    val container = LocalContainer.current
    val tick = rememberResumeTick()
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val activity = context as? android.app.Activity

    val rows = remember(tick) {
        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val micState = PermissionInterpreter.interpret(true, mic, activity?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == true)
        val notif = NotificationHelper.canNotify(context)
        val notifState = PermissionInterpreter.interpret(Build.VERSION.SDK_INT >= 33, notif, false).let { if (Build.VERSION.SDK_INT < 33 && !notif) PermState.NOT_GRANTED else it }
        val write = container.system.canWriteSettings
        listOf(
            PermRow("Microphone", "Only used when you tap the mic in GBZ AI for voice commands. GBZ OS never records in the background.", micState, PermissionInterpreter.describe(micState),
                if (!mic) "Allow" else null) { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            PermRow("Notifications", "Lets reminders and the focus timer alert you. Nothing is sent anywhere.", notifState, PermissionInterpreter.describe(notifState),
                if (!notif) "Allow" else null) {
                if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else openAppNotificationSettings(context)
            },
            PermRow("Modify system settings", "Optional. Needed only for the brightness slider in the control center.",
                if (write) PermState.GRANTED else PermState.NOT_GRANTED, if (write) "Granted" else "Not granted", if (!write) "Open settings" else "Review") { container.system.openWriteSettingsPermission() },
            PermRow("Notification access (listener)", "Not included in this release. GBZ OS cannot read your notifications.", null, "Not used", null, null),
            PermRow("Display over other apps", "Not included in this release. GBZ OS draws no overlays.", null, "Not used", null, null),
            PermRow("Usage access", "Not used. “Recent apps” only counts launches you make through GBZ OS.", null, "Not used", null, null),
            PermRow("Camera", "Not used. The flashlight works without the camera permission.", null, "Not used", null, null),
            PermRow("Internet", "GBZ OS declares no internet permission, so it cannot send your data anywhere.", null, "Not requested", null, null),
        )
    }

    GbzScreen("Privacy center", onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
            Text("GBZ OS is offline-first. Every permission is optional and explained here; denying one only disables the feature that needs it.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            rows.forEach { r ->
                GlassPanel(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when (r.state) { PermState.GRANTED -> Icons.Rounded.CheckCircle; null -> Icons.Rounded.RemoveCircleOutline; else -> Icons.Rounded.Lock },
                                null, tint = when (r.state) { PermState.GRANTED -> p.success; null -> p.textSecondary; else -> p.highlight },
                            )
                            Spacer(Modifier.width(GbzSpacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Text(r.statusText, style = MaterialTheme.typography.labelMedium, color = p.highlight)
                            }
                        }
                        Spacer(Modifier.height(GbzSpacing.sm))
                        Text(r.why, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        if (r.actionLabel != null && r.action != null) { Spacer(Modifier.height(GbzSpacing.sm)); GhostButton(r.actionLabel, r.action) }
                    }
                }
            }
            GhostButton("Open GBZ OS in Android app settings", { container.system.openAppPermissionSettings() }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Settings)
            Card3(title = "Our promises") {
                listOf("No hidden recording or surveillance", "No credential collection", "No root access or device-admin rights", "No ads, trackers or analytics", "Notes, reminders and history stay on this device", "Backups are written only where you choose, via Android's file picker").forEach {
                    Text("• $it", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                }
            }
            Spacer(Modifier.height(GbzSpacing.lg))
        }
    }
}
