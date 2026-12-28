package com.gbz.os.core.platform

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale

object Format {
    fun bytes(b: Long): String {
        if (b < 1024) return "$b B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var v = b.toDouble()
        var i = -1
        while (v >= 1024 && i < units.size - 1) { v /= 1024; i++ }
        return String.format(Locale.US, "%.1f %s", v, units[i])
    }
}

data class BatteryState(
    val percent: Int,
    val charging: Boolean,
    val source: String,
    val temperatureC: Float?,
    val health: String,
    val status: String,
) {
    companion object {
        fun from(level: Int, scale: Int, statusCode: Int, plugged: Int, tempTenths: Int, healthCode: Int): BatteryState {
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else -1
            val charging = statusCode == BatteryManager.BATTERY_STATUS_CHARGING || statusCode == BatteryManager.BATTERY_STATUS_FULL
            return BatteryState(
                percent = pct,
                charging = charging,
                source = when (plugged) {
                    BatteryManager.BATTERY_PLUGGED_AC -> "AC charger"
                    BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                    0 -> "Not plugged in"
                    else -> "Other"
                },
                temperatureC = if (tempTenths > 0) tempTenths / 10f else null,
                health = when (healthCode) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
                    BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
                    BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure reported"
                    else -> "Not reported"
                },
                status = when (statusCode) {
                    BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                    BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                    BatteryManager.BATTERY_STATUS_FULL -> "Full"
                    BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
                    else -> "Unknown"
                },
            )
        }
    }
}

data class StorageState(val totalBytes: Long, val freeBytes: Long) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)
    val usedFraction: Float get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes else 0f
    val isLow: Boolean get() = totalBytes > 0 && freeBytes.toFloat() / totalBytes < 0.10f
}

data class MemoryState(val totalBytes: Long, val availableBytes: Long, val lowMemory: Boolean, val thresholdBytes: Long) {
    val usedFraction: Float get() = if (totalBytes > 0) (totalBytes - availableBytes).toFloat() / totalBytes else 0f
}

data class NetworkState(
    val connected: Boolean,
    val type: String,
    val wifiEnabled: Boolean?,
    val bluetoothEnabled: Boolean?,
)

data class DeviceOverview(
    val brand: String, val manufacturer: String, val model: String, val device: String,
    val androidVersion: String, val sdk: Int, val buildId: String, val securityPatch: String,
    val abi: String, val screenWidthPx: Int, val screenHeightPx: Int, val densityDpi: Int,
)

data class ControlSnapshot(
    val wifiOn: Boolean?, val bluetoothOn: Boolean?, val airplaneOn: Boolean, val dndOn: Boolean?,
    val autoRotate: Boolean, val network: NetworkState,
)

/** Reads standard, publicly exposed Android information only. Nothing here is estimated or invented. */
class DeviceInfoProvider(private val context: Context) {

    fun batteryFlow(): Flow<BatteryState> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) { trySend(parse(intent)) }
        }
        val sticky = ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        sticky?.let { trySend(parse(it)) }
        awaitClose { runCatching { context.unregisterReceiver(receiver) } }
    }

    fun batteryNow(): BatteryState? {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        return parse(i)
    }

    private fun parse(i: Intent) = BatteryState.from(
        level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
        scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
        statusCode = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1),
        plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1),
        tempTenths = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1),
        healthCode = i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1),
    )

    fun storage(): StorageState? = try {
        val stat = StatFs(Environment.getDataDirectory().path)
        StorageState(stat.totalBytes, stat.availableBytes)
    } catch (e: Exception) { null }

    fun memory(): MemoryState? = try {
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        MemoryState(mi.totalMem, mi.availMem, mi.lowMemory, mi.threshold)
    } catch (e: Exception) { null }

    fun network(): NetworkState {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
        val type = when {
            caps == null -> "No connection"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth tethering"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val wifi = runCatching { context.applicationContext.getSystemService(WifiManager::class.java)?.isWifiEnabled }.getOrNull()
        val bt = runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled }.getOrNull()
        return NetworkState(caps != null, type, wifi, bt)
    }

    fun controlSnapshot(): ControlSnapshot {
        val cr = context.contentResolver
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        val dnd = runCatching {
            val f = nm.currentInterruptionFilter
            if (f == android.app.NotificationManager.INTERRUPTION_FILTER_UNKNOWN) null
            else f != android.app.NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrNull()
        val net = network()
        return ControlSnapshot(
            wifiOn = net.wifiEnabled,
            bluetoothOn = net.bluetoothEnabled,
            airplaneOn = runCatching { Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) == 1 }.getOrDefault(false),
            dndOn = dnd,
            autoRotate = runCatching { Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, 0) == 1 }.getOrDefault(false),
            network = net,
        )
    }

    fun overview(): DeviceOverview {
        val dm = context.resources.displayMetrics
        return DeviceOverview(
            brand = Build.BRAND.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            sdk = Build.VERSION.SDK_INT,
            buildId = Build.DISPLAY.orEmpty(),
            securityPatch = Build.VERSION.SECURITY_PATCH.orEmpty(),
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            screenWidthPx = dm.widthPixels,
            screenHeightPx = dm.heightPixels,
            densityDpi = dm.densityDpi,
        )
    }
}
