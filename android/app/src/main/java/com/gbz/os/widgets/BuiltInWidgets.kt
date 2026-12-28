package com.gbz.os.widgets

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gbz.os.core.database.ReminderEntity
import com.gbz.os.core.datastore.ClockStyle
import com.gbz.os.core.datastore.GbzSettings
import com.gbz.os.core.designsystem.*
import com.gbz.os.core.platform.BatteryState
import com.gbz.os.core.platform.DeviceOverview
import com.gbz.os.core.platform.Format
import com.gbz.os.core.platform.StorageState
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** Minute-aligned clock tick so the clock recomposes once per minute, not every frame. */
@Composable
fun rememberNowMillis(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(60_000 - (value % 60_000) + 50)
    }
}

private val shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 10f)

@Composable
fun ClockWidget(settings: GbzSettings, battery: BatteryState?, modifier: Modifier = Modifier) {
    val p = LocalGbz.current
    val now by rememberNowMillis()
    val zone = ZoneId.systemDefault()
    val z = Instant.ofEpochMilli(now).atZone(zone)
    val time = z.format(DateTimeFormatter.ofPattern(if (settings.use24h) "HH:mm" else "h:mm", Locale.getDefault()))
    val ampm = if (settings.use24h) "" else z.format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    val date = z.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    val textColor = if (p.isLight) p.textPrimary else Color.White
    val desc = "$time $ampm, $date"
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = desc }) {
        when (settings.clockStyle) {
            ClockStyle.LARGE -> {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(time, style = MaterialTheme.typography.displayLarge.copy(shadow = shadow), color = textColor)
                    if (ampm.isNotEmpty()) Text(ampm, style = MaterialTheme.typography.titleMedium, color = textColor.copy(alpha = 0.8f), modifier = Modifier.padding(start = 6.dp, bottom = 14.dp))
                }
                Text(date, style = MaterialTheme.typography.titleMedium.copy(shadow = shadow), color = textColor.copy(alpha = 0.85f))
            }
            ClockStyle.COMPACT -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(time + if (ampm.isNotEmpty()) " $ampm" else "", style = MaterialTheme.typography.displayMedium.copy(shadow = shadow), color = textColor)
                Spacer(Modifier.width(GbzSpacing.md))
                Text(date, style = MaterialTheme.typography.bodyMedium, color = textColor.copy(alpha = 0.85f))
            }
            ClockStyle.MINIMAL -> Text(
                "$time${if (ampm.isNotEmpty()) " $ampm" else ""}  ·  ${z.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))}",
                style = MaterialTheme.typography.titleLarge.copy(shadow = shadow), color = textColor,
            )
        }
        if (battery != null && battery.percent >= 0) {
            Spacer(Modifier.height(GbzSpacing.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (battery.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd, null, tint = textColor.copy(alpha = 0.85f), modifier = Modifier.size(GbzIconSize.sm))
                Spacer(Modifier.width(4.dp))
                Text("${battery.percent}%" + if (battery.charging) " • charging" else "", style = MaterialTheme.typography.labelMedium, color = textColor.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
fun BatteryWidget(battery: BatteryState?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val p = LocalGbz.current
    GlassPanel(modifier.heightIn(min = GbzWidgetSize.minHeight), onClick = onClick, onClickLabel = "Open device dashboard") {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (battery?.charging == true) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd, null, tint = p.highlight, modifier = Modifier.size(GbzIconSize.md))
                Spacer(Modifier.width(GbzSpacing.sm))
                Text("Battery", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
            }
            Spacer(Modifier.height(GbzSpacing.sm))
            if (battery == null || battery.percent < 0) {
                Text("Not reported", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            } else {
                Text("${battery.percent}%", style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                Spacer(Modifier.height(GbzSpacing.xs))
                ProgressBar(battery.percent / 100f, warn = battery.percent <= 15 && !battery.charging)
                Spacer(Modifier.height(GbzSpacing.xs))
                Text(battery.status, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
            }
        }
    }
}

@Composable
fun StorageWidget(storage: StorageState?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val p = LocalGbz.current
    GlassPanel(modifier.heightIn(min = GbzWidgetSize.minHeight), onClick = onClick, onClickLabel = "Open device dashboard") {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storage, null, tint = p.highlight, modifier = Modifier.size(GbzIconSize.md))
                Spacer(Modifier.width(GbzSpacing.sm))
                Text("Storage", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
            }
            Spacer(Modifier.height(GbzSpacing.sm))
            if (storage == null) {
                Text("Unavailable", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            } else {
                Text("${(storage.usedFraction * 100).toInt()}%", style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                Spacer(Modifier.height(GbzSpacing.xs))
                ProgressBar(storage.usedFraction, warn = storage.isLow)
                Spacer(Modifier.height(GbzSpacing.xs))
                Text("${Format.bytes(storage.freeBytes)} free" + if (storage.isLow) " – low" else "", style = MaterialTheme.typography.bodySmall, color = if (storage.isLow) p.danger else p.textSecondary)
            }
        }
    }
}

@Composable
fun DeviceWidget(o: DeviceOverview, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val p = LocalGbz.current
    GlassPanel(modifier.fillMaxWidth(), onClick = onClick, onClickLabel = "Open device dashboard") {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PhoneAndroid, null, tint = p.highlight, modifier = Modifier.size(GbzIconSize.md))
                Spacer(Modifier.width(GbzSpacing.sm))
                Text("This device", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
            }
            Spacer(Modifier.height(GbzSpacing.sm))
            Text("${o.manufacturer.replaceFirstChar { it.uppercase() }} ${o.model}", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            Text("Android ${o.androidVersion} • API ${o.sdk} • ${o.screenWidthPx}×${o.screenHeightPx}", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
        }
    }
}

@Composable
fun RemindersWidget(reminders: List<ReminderEntity>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalGbz.current
    GlassPanel(modifier.fillMaxWidth(), onClick = onClick, onClickLabel = "Open reminders") {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Alarm, null, tint = p.highlight, modifier = Modifier.size(GbzIconSize.md))
                Spacer(Modifier.width(GbzSpacing.sm))
                Text("Upcoming reminders", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
            }
            Spacer(Modifier.height(GbzSpacing.sm))
            if (reminders.isEmpty()) {
                Text("Nothing scheduled. Tap to add a reminder.", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            } else {
                reminders.forEach {
                    Text(it.title, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary, maxLines = 1)
                    Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it.triggerAt)), style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    Spacer(Modifier.height(GbzSpacing.xs))
                }
            }
        }
    }
}

@Composable
fun SearchWidget(onSearch: () -> Unit, onVoice: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalGbz.current
    GlassPanel(modifier.fillMaxWidth(), onClick = onSearch, onClickLabel = "Open search", contentPadding = GbzSpacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 40.dp)) {
            Icon(Icons.Rounded.Search, null, tint = p.textSecondary)
            Spacer(Modifier.width(GbzSpacing.md))
            Text("Search apps, settings, notes…", style = MaterialTheme.typography.bodyLarge, color = p.textSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
            Icon(Icons.Rounded.AutoAwesome, "Ask GBZ AI", tint = p.accent, modifier = Modifier.bounceClick(onVoice).padding(8.dp))
        }
    }
}
