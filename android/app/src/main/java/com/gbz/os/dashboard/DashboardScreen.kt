package com.gbz.os.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gbz.os.AppContainer
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.platform.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DashboardState(
    val loading: Boolean = true, val error: String? = null,
    val overview: DeviceOverview? = null, val storage: StorageState? = null,
    val memory: MemoryState? = null, val network: NetworkState? = null,
)

class DashboardViewModel(private val c: AppContainer) : ViewModel() {
    val state = MutableStateFlow(DashboardState())
    val battery = c.battery
    init { load() }
    fun load() {
        viewModelScope.launch {
            state.value = state.value.copy(loading = true, error = null)
            try {
                val s = withContext(Dispatchers.IO) {
                    DashboardState(false, null, c.device.overview(), c.device.storage(), c.device.memory(), c.device.network())
                }
                state.value = s
            } catch (e: Exception) {
                state.value = DashboardState(false, "Android didn't return the device information.")
            }
        }
    }
}

@Composable
fun DashboardScreen(onBack: () -> Unit) {
    val p = LocalGbz.current
    val vm = gbzViewModel { DashboardViewModel(it) }
    val st by vm.state.collectAsStateWithLifecycle()
    val b by vm.battery.collectAsStateWithLifecycle()
    GbzScreen("Device dashboard", onBack, actions = { IconButton(onClick = vm::load) { Icon(Icons.Rounded.Refresh, "Refresh", tint = p.textPrimary) } }) {
        when {
            st.loading && st.overview == null -> LoadingState("Reading device information…")
            st.error != null -> ErrorState(st.error.orEmpty(), vm::load)
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
                Text("Values below are read from standard Android APIs. This is not a hardware diagnostic test.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                st.overview?.let { o ->
                    Card3(title = "Device overview") {
                        InfoRow("Brand", o.brand); InfoRow("Manufacturer", o.manufacturer); InfoRow("Model", o.model)
                        InfoRow("Android", "${o.androidVersion} (API ${o.sdk})"); InfoRow("Security patch", o.securityPatch.ifBlank { "Not reported" })
                        InfoRow("Build", o.buildId); InfoRow("CPU ABI", o.abi.ifBlank { "Not reported" })
                        InfoRow("Screen", "${o.screenWidthPx} × ${o.screenHeightPx} px @ ${o.densityDpi} dpi")
                    }
                }
                Card3(title = "Battery") {
                    if (b == null || b!!.percent < 0) Text("Battery information isn't reported on this device.", color = p.textSecondary) else {
                        val x = b!!
                        InfoRow("Level", "${x.percent}%"); ProgressBar(x.percent / 100f, warn = x.percent <= 15 && !x.charging)
                        InfoRow("Status", x.status); InfoRow("Power source", x.source)
                        InfoRow("Temperature", x.temperatureC?.let { "%.1f °C".format(it) } ?: "Not reported"); InfoRow("Health (as reported by Android)", x.health)
                    }
                }
                Card3(title = "Storage (internal)") {
                    val s = st.storage
                    if (s == null) Text("Storage information is unavailable.", color = p.textSecondary) else {
                        InfoRow("Total", Format.bytes(s.totalBytes)); InfoRow("Used", Format.bytes(s.usedBytes)); InfoRow("Available", Format.bytes(s.freeBytes))
                        ProgressBar(s.usedFraction, warn = s.isLow); Text("${(s.usedFraction * 100).toInt()}% used" + if (s.isLow) " – storage is running low" else "", style = MaterialTheme.typography.bodySmall, color = if (s.isLow) p.danger else p.textSecondary)
                    }
                }
                Card3(title = "Memory (whole system)") {
                    val m = st.memory
                    if (m == null) Text("Memory information is unavailable.", color = p.textSecondary) else {
                        InfoRow("Total RAM", Format.bytes(m.totalBytes)); InfoRow("Available", Format.bytes(m.availableBytes))
                        InfoRow("Memory status", if (m.lowMemory) "Low" else "Normal"); ProgressBar(m.usedFraction, warn = m.lowMemory)
                        Text("Device-wide figures reported by Android, not the amount available to GBZ OS.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    }
                }
                Card3(title = "Connectivity") {
                    val n = st.network
                    if (n == null) Text("Unavailable", color = p.textSecondary) else {
                        InfoRow("Network", if (n.connected) "Connected" else "Not connected"); InfoRow("Connection type", n.type)
                        InfoRow("Wi-Fi", n.wifiEnabled?.let { if (it) "On" else "Off" } ?: "Not reported")
                        InfoRow("Bluetooth", n.bluetoothEnabled?.let { if (it) "On" else "Off" } ?: "Not reported")
                    }
                }
            }
        }
    }
}
