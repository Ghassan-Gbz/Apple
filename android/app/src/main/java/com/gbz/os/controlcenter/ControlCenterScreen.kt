package com.gbz.os.controlcenter

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gbz.os.AppContainer
import com.gbz.os.core.datastore.K
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.platform.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class TileId(val title: String) {
    FLASHLIGHT("Flashlight"), WIFI("Wi-Fi"), BLUETOOTH("Bluetooth"), MOBILE("Mobile network"), AIRPLANE("Airplane mode"),
    DND("Do Not Disturb"), ROTATION("Auto-rotate"), DISPLAY("Display"), SOUND("Sound"), BATTERY_SAVER("Battery saver"),
}

data class ControlState(
    val snapshot: ControlSnapshot? = null, val brightness: Int = 128, val canWrite: Boolean = false,
    val volume: Int = 0, val volumeMax: Int = 0, val hasFlash: Boolean = false,
)

class ControlViewModel(private val c: AppContainer) : ViewModel() {
    val state = MutableStateFlow(ControlState())
    val torch = c.system.torchOn
    val battery = c.battery
    val settings = c.settingsState

    fun refresh() {
        val (v, m) = c.system.volume()
        state.value = ControlState(c.device.controlSnapshot(), c.system.brightness(), c.system.canWriteSettings, v, m, c.system.hasFlashlight)
    }

    private fun say(r: ActionResult) { if (!r.isSuccess) c.messages.tryEmit(r.text) }
    fun setBrightness(v: Int) { say(c.system.setBrightness(v)); state.value = state.value.copy(brightness = v) }
    fun setVolume(v: Int) { say(c.system.setVolume(v)); state.value = state.value.copy(volume = v) }
    fun toggleTorch() { say(c.system.setTorch(!torch.value)) }
    fun open(t: SettingsTarget) { say(c.system.openSettings(t)) }
    fun grantWrite() { say(c.system.openWriteSettingsPermission()) }

    fun saveOrder(order: List<TileId>, hidden: Set<TileId>) {
        c.settings.putAll { it[K.tileOrder] = order.joinToString(",") { t -> t.name }; it[K.hiddenTiles] = hidden.map { t -> t.name }.toSet() }
    }
    fun setCompact(b: Boolean) = c.settings.put(K.compactTiles, b)
    fun reset() = c.settings.putAll { it.remove(K.tileOrder); it.remove(K.hiddenTiles); it.remove(K.compactTiles) }
    fun shortcuts() = c.shortcuts.favorites.catch { emit(emptyList()) }
    fun launchPkg(pkg: String) { c.apps.find(pkg)?.let { say(c.apps.launch(it)) } }
}

private fun iconFor(t: TileId): ImageVector = when (t) {
    TileId.FLASHLIGHT -> Icons.Rounded.FlashlightOn; TileId.WIFI -> Icons.Rounded.Wifi; TileId.BLUETOOTH -> Icons.Rounded.Bluetooth
    TileId.MOBILE -> Icons.Rounded.SignalCellularAlt; TileId.AIRPLANE -> Icons.Rounded.AirplanemodeActive
    TileId.DND -> Icons.Rounded.DoNotDisturbOn; TileId.ROTATION -> Icons.Rounded.ScreenRotation; TileId.DISPLAY -> Icons.Rounded.Brightness6
    TileId.SOUND -> Icons.Rounded.VolumeUp; TileId.BATTERY_SAVER -> Icons.Rounded.BatterySaver
}

private fun Boolean?.onOff(): String = when (this) { true -> "On"; false -> "Off"; null -> "Open settings" }

@Composable
fun ControlCenterScreen(onBack: () -> Unit) {
    val p = LocalGbz.current
    val vm = gbzViewModel { ControlViewModel(it) }
    val st by vm.state.collectAsStateWithLifecycle()
    val torch by vm.torch.collectAsStateWithLifecycle()
    val battery by vm.battery.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val tick = rememberResumeTick()
    LaunchedEffect(tick) { vm.refresh() }
    var editing by remember { mutableStateOf(false) }

    val storedOrder = s?.tileOrder?.mapNotNull { n -> TileId.entries.firstOrNull { it.name == n } } ?: emptyList()
    val order = remember(storedOrder) { (storedOrder + TileId.entries.filter { it !in storedOrder }) }
    val hidden = remember(s?.hiddenTiles) { (s?.hiddenTiles ?: emptySet()).mapNotNull { n -> TileId.entries.firstOrNull { it.name == n } }.toSet() }
    val compact = s?.compactTiles ?: false
    val snap = st.snapshot

    GbzScreen("Control center", onBack, actions = {
        IconButton(onClick = { editing = !editing }) { Icon(if (editing) Icons.Rounded.Check else Icons.Rounded.Edit, if (editing) "Finish editing tiles" else "Edit tiles", tint = p.textPrimary) }
    }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GbzSpacing.lg), verticalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
            Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
                GlassPanel(Modifier.weight(1f)) {
                    Column {
                        Text("Battery", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        Text(battery?.percent?.takeIf { it >= 0 }?.let { "$it%" } ?: "–", style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                        Text(battery?.status ?: "Not reported", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    }
                }
                GlassPanel(Modifier.weight(1f)) {
                    Column {
                        Text("Network", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        Text(snap?.network?.type ?: "–", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                        Text(if (snap?.network?.connected == true) "Connected" else "Not connected", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    }
                }
            }
            Card3(title = "Brightness") {
                if (!st.canWrite) {
                    Text("Android requires the “Modify system settings” permission before an app can change brightness.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    Spacer(Modifier.height(GbzSpacing.sm))
                    PrimaryButton("Grant in Android settings", vm::grantWrite)
                } else {
                    GbzSlider("Screen brightness", st.brightness / 255f, { vm.setBrightness((it * 255).toInt().coerceIn(1, 255)) }, valueText = "${st.brightness * 100 / 255}%")
                }
            }
            Card3(title = "Media volume") {
                if (st.volumeMax <= 0) Text("Volume information is unavailable.", color = p.textSecondary)
                else GbzSlider("Media volume", st.volume.toFloat(), { vm.setVolume(it.toInt()) }, 0f..st.volumeMax.toFloat(), "${st.volume}/${st.volumeMax}")
            }
            if (editing) {
                Card3(title = "Edit tiles") {
                    Text("Reorder or hide tiles. Changes save instantly.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    order.forEachIndexed { i, t ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(iconFor(t), null, tint = p.highlight)
                            Text(t.title, Modifier.weight(1f).padding(start = GbzSpacing.md), color = p.textPrimary)
                            IconButton(onClick = { if (i > 0) vm.saveOrder(order.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }, hidden) }, enabled = i > 0) { Icon(Icons.Rounded.KeyboardArrowUp, "Move ${t.title} up", tint = p.textPrimary) }
                            IconButton(onClick = { if (i < order.size - 1) vm.saveOrder(order.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }, hidden) }, enabled = i < order.size - 1) { Icon(Icons.Rounded.KeyboardArrowDown, "Move ${t.title} down", tint = p.textPrimary) }
                            Switch(checked = t !in hidden, onCheckedChange = { on -> vm.saveOrder(order, if (on) hidden - t else hidden + t) })
                        }
                    }
                    ToggleRow("Compact layout", "Smaller tiles, three per row", compact, vm::setCompact)
                    GhostButton("Restore defaults", vm::reset)
                }
            }
            val visible = order.filter { it !in hidden }
            val cols = if (compact) 3 else 2
            visible.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.md)) {
                    row.forEach { t ->
                        val (state, active, action) = when (t) {
                            TileId.FLASHLIGHT -> Triple(if (!st.hasFlash) "Not available" else torch.onOff(), torch, { vm.toggleTorch() })
                            TileId.WIFI -> Triple(snap?.wifiOn.onOff(), snap?.wifiOn == true, { vm.open(SettingsTarget.WIFI) })
                            TileId.BLUETOOTH -> Triple(snap?.bluetoothOn.onOff(), snap?.bluetoothOn == true, { vm.open(SettingsTarget.BLUETOOTH) })
                            TileId.MOBILE -> Triple(if (snap?.network?.type == "Mobile data") "Connected" else "Open settings", snap?.network?.type == "Mobile data", { vm.open(SettingsTarget.MOBILE_NETWORK) })
                            TileId.AIRPLANE -> Triple(snap?.airplaneOn.onOff(), snap?.airplaneOn == true, { vm.open(SettingsTarget.AIRPLANE) })
                            TileId.DND -> Triple(snap?.dndOn.onOff(), snap?.dndOn == true, { vm.open(SettingsTarget.SOUND) })
                            TileId.ROTATION -> Triple(if (snap?.autoRotate == true) "Auto" else "Locked", snap?.autoRotate == true, { vm.open(SettingsTarget.DISPLAY) })
                            TileId.DISPLAY -> Triple("Open settings", false, { vm.open(SettingsTarget.DISPLAY) })
                            TileId.SOUND -> Triple("Open settings", false, { vm.open(SettingsTarget.SOUND) })
                            TileId.BATTERY_SAVER -> Triple("Open settings", false, { vm.open(SettingsTarget.BATTERY_SAVER) })
                        }
                        GlassPanel(Modifier.weight(1f), highlight = active, onClick = action, onClickLabel = if (t == TileId.FLASHLIGHT) "Toggle flashlight" else "Open ${t.title} settings", contentPadding = if (compact) GbzSpacing.md else GbzSpacing.lg) {
                            Column {
                                Icon(iconFor(t), null, tint = if (active) p.highlight else p.textSecondary, modifier = Modifier.size(GbzIconSize.md))
                                Spacer(Modifier.height(GbzSpacing.sm))
                                Text(t.title, style = MaterialTheme.typography.titleSmall, color = p.textPrimary, maxLines = 1)
                                if (!compact) Text(state, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, maxLines = 1)
                            }
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text("Android only lets apps change Wi-Fi, Bluetooth, mobile data and airplane mode from its own screens, so those tiles show the real current state and open the matching system page.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
            Spacer(Modifier.height(GbzSpacing.lg))
        }
    }
}
