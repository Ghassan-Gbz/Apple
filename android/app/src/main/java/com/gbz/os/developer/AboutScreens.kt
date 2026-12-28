package com.gbz.os.developer

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gbz.os.AppContainer
import com.gbz.os.BuildConfig
import com.gbz.os.R
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.navigation.Routes
import com.gbz.os.core.platform.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun isDefaultHome(context: Context): Boolean = runCatching {
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    context.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName
}.getOrDefault(false)

@Composable
fun AboutScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val p = LocalGbz.current
    GbzScreen(stringResource(R.string.nav_about), onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GbzSpacing.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
            GbzLogo(96.dp)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, color = p.textPrimary)
            Text(stringResource(R.string.app_full_name), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary, textAlign = TextAlign.Center)
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.titleMedium, color = p.highlight)
            Text(stringResource(R.string.developed_by), style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
            Card3(title = "Version") {
                InfoRow("Version", BuildConfig.VERSION_NAME); InfoRow("Version code", BuildConfig.VERSION_CODE.toString())
                InfoRow("Release channel", BuildConfig.RELEASE_CHANNEL); InfoRow("Build number", BuildConfig.BUILD_NUMBER); InfoRow("Application ID", BuildConfig.APPLICATION_ID)
            }
            Card3(title = "Privacy") {
                Text("GBZ OS works fully offline. It declares no internet permission, contains no analytics and stores everything on your device. See the Privacy center for every permission.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Spacer(Modifier.height(GbzSpacing.sm))
                GhostButton("Open Privacy center", { onNavigate(Routes.PRIVACY) })
            }
            Card3(title = "Open-source credits & licenses") {
                listOf("Kotlin – Apache 2.0", "Jetpack Compose, AndroidX (Room, DataStore, WorkManager, Navigation, Lifecycle) – Apache 2.0", "Material 3 & Material Icons – Apache 2.0", "kotlinx.coroutines – Apache 2.0", "org.json (tests only) – JSON License").forEach {
                    Text("• $it", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                }
                Text("GBZ OS itself: see LICENSES.md in the project.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
            }
            Card3(title = "Feedback") {
                Text("Open an issue in the project's GitHub repository. GBZ OS never sends feedback or crash data automatically.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            }
            GhostButton("Diagnostics", { onNavigate(Routes.DIAGNOSTICS) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.HealthAndSafety)
            Spacer(Modifier.height(GbzSpacing.lg))
        }
    }
}

data class Check(val name: String, val value: String, val ok: Boolean?)

class DiagnosticsViewModel(private val c: AppContainer) : ViewModel() {
    val checks = MutableStateFlow<List<Check>?>(null)
    init { run() }
    fun run() {
        viewModelScope.launch {
            checks.value = null
            val ctx = c.context
            val list = withContext(Dispatchers.IO) {
                val dbCheck = runCatching { c.db.noteDao().count(); c.db.reminderDao().count(); "Open – ${c.db.noteDao().count()} notes, ${c.db.reminderDao().count()} reminders" }
                val s = c.settings.current()
                listOf(
                    Check("App version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", true),
                    Check("Build", "${if (BuildConfig.DEBUG) "debug" else "release"} • #${BuildConfig.BUILD_NUMBER} • ${BuildConfig.RELEASE_CHANNEL}", true),
                    Check("Database", dbCheck.getOrElse { "Error: could not open" }, dbCheck.isSuccess),
                    Check("Theme", "${s.themeId}${if (s.customHue >= 0) " + custom accent" else ""}", true),
                    Check("Default launcher", if (isDefaultHome(ctx)) "GBZ OS is the default home app" else "Not the default home app", isDefaultHome(ctx)),
                    Check("Installed apps discovered", "${c.apps.apps.value.size} via LauncherApps", c.apps.apps.value.isNotEmpty()),
                    Check("Microphone permission", if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) "Granted" else "Not granted (optional)", null),
                    Check("Notifications", if (NotificationHelper.canNotify(ctx)) "Allowed" else "Blocked (reminders can't alert)", NotificationHelper.canNotify(ctx)),
                    Check("Modify system settings", if (c.system.canWriteSettings) "Granted" else "Not granted (optional)", null),
                    Check("Widgets", "Built-in GBZ widgets only. Third-party widget hosting is not in this release.", null),
                    Check("Optional services", "Notification listener and floating assistant are not included in this release.", null),
                    Check("Speech", c.speech.capability().description, c.speech.capability().available),
                    Check("Flashlight hardware", if (c.system.hasFlashlight) "Available" else "Not available", null),
                    Check("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", true),
                )
            }
            checks.value = list
        }
    }
}

@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val p = LocalGbz.current
    val vm = gbzViewModel { DiagnosticsViewModel(it) }
    val checks by vm.checks.collectAsStateWithLifecycle()
    GbzScreen(stringResource(R.string.nav_diagnostics), onBack, actions = { IconButton(onClick = vm::run) { Icon(Icons.Rounded.Refresh, "Run again", tint = p.textPrimary) } }) {
        val list = checks
        if (list == null) LoadingState("Running checks…") else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.sm)) {
            Text("Reads standard Android state only. No data leaves your device.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
            list.forEach { ch ->
                GlassPanel(Modifier.fillMaxWidth(), contentPadding = GbzSpacing.md) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(when (ch.ok) { true -> Icons.Rounded.CheckCircle; false -> Icons.Rounded.Warning; null -> Icons.Rounded.Info }, null, tint = when (ch.ok) { true -> p.success; false -> p.danger; null -> p.textSecondary })
                        Spacer(Modifier.width(GbzSpacing.md))
                        Column { Text(ch.name, style = MaterialTheme.typography.titleSmall, color = p.textPrimary); Text(ch.value, style = MaterialTheme.typography.bodySmall, color = p.textSecondary) }
                    }
                }
            }
        }
    }
}
