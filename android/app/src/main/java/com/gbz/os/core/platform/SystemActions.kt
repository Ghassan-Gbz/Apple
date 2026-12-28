package com.gbz.os.core.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Every interaction with protected Android settings goes through here and returns a structured result. */
class SystemActions(private val context: Context) {
    private val cameraManager: CameraManager? = context.getSystemService(CameraManager::class.java)
    private val audio: AudioManager? = context.getSystemService(AudioManager::class.java)

    private val torchId: String? by lazy {
        runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val c = cameraManager.getCameraCharacteristics(id)
                c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
    }

    private val _torchOn = MutableStateFlow(false)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()
    val hasFlashlight: Boolean get() = torchId != null

    init {
        runCatching {
            cameraManager?.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchId) _torchOn.value = enabled
                }
            }, Handler(Looper.getMainLooper()))
        }
    }

    fun setTorch(on: Boolean): ActionResult {
        val id = torchId ?: return ActionResult.Unsupported("This device has no controllable flashlight.")
        return try {
            cameraManager!!.setTorchMode(id, on)
            ActionResult.Success(if (on) "Flashlight is on." else "Flashlight is off.")
        } catch (e: CameraAccessException) {
            ActionResult.Restricted("The camera is in use by another app, so the flashlight can't be changed right now.")
        } catch (e: IllegalArgumentException) {
            ActionResult.Failed("The flashlight is not available.")
        } catch (e: SecurityException) {
            ActionResult.Restricted("Android denied flashlight access.")
        }
    }

    private fun start(intent: Intent): ActionResult = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ActionResult.Success()
    } catch (e: ActivityNotFoundException) {
        ActionResult.NotFound("No app on this device can handle that request.")
    } catch (e: SecurityException) {
        ActionResult.Restricted("Android blocked that request.")
    } catch (e: Exception) {
        ActionResult.Failed("That request failed.")
    }

    private fun actionFor(target: SettingsTarget): String = when (target) {
        SettingsTarget.WIFI -> Settings.ACTION_WIFI_SETTINGS
        SettingsTarget.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
        SettingsTarget.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
        SettingsTarget.SOUND -> Settings.ACTION_SOUND_SETTINGS
        SettingsTarget.BATTERY_SAVER -> Settings.ACTION_BATTERY_SAVER_SETTINGS
        SettingsTarget.PRIVACY -> Settings.ACTION_PRIVACY_SETTINGS
        SettingsTarget.LOCATION -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
        SettingsTarget.AIRPLANE -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
        SettingsTarget.MOBILE_NETWORK -> Settings.ACTION_WIRELESS_SETTINGS
        SettingsTarget.APPS -> Settings.ACTION_APPLICATION_SETTINGS
        SettingsTarget.SYSTEM -> Settings.ACTION_SETTINGS
    }

    fun openSettings(target: SettingsTarget): ActionResult {
        val r = start(Intent(actionFor(target)))
        if (r is ActionResult.NotFound && target != SettingsTarget.SYSTEM) {
            val fallback = start(Intent(Settings.ACTION_SETTINGS))
            return if (fallback.isSuccess) ActionResult.Success("Opened Android settings (the ${target.label} page is not available on this device).") else fallback
        }
        return if (r.isSuccess) ActionResult.Success("Opened ${target.label} settings.") else r
    }

    fun openAppInfo(pkg: String): ActionResult =
        start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))

    /** Starts Android's own uninstall confirmation. GBZ OS never uninstalls anything silently. */
    fun requestUninstall(pkg: String): ActionResult =
        start(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))

    fun openWriteSettingsPermission(): ActionResult =
        start(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))

    fun openAppPermissionSettings(): ActionResult = openAppInfo(context.packageName)

    fun openHomeSettings(): ActionResult {
        val r = start(Intent(Settings.ACTION_HOME_SETTINGS))
        if (r.isSuccess) return r
        val r2 = start(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        return if (r2.isSuccess) r2 else openSettings(SettingsTarget.SYSTEM)
    }

    /** Package of the app Android would use for [intent], excluding the system resolver. */
    fun defaultPackageFor(intent: Intent): String? = runCatching {
        val ri = context.packageManager.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        ri?.activityInfo?.packageName?.takeIf { it != "android" && it != context.packageName }
    }.getOrNull()

    fun startIntent(intent: Intent): ActionResult = start(intent)

    // ---- brightness / volume --------------------------------------------------------------

    val canWriteSettings: Boolean get() = Settings.System.canWrite(context)

    fun brightness(): Int = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)

    fun setBrightness(value: Int): ActionResult {
        if (!canWriteSettings) {
            return ActionResult.PermissionRequired(PermissionKind.WRITE_SETTINGS, "Brightness control needs the 'Modify system settings' permission.")
        }
        return try {
            val cr = context.contentResolver
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, value.coerceIn(1, 255))
            ActionResult.Success()
        } catch (e: Exception) {
            ActionResult.Failed("Android refused the brightness change.")
        }
    }

    fun volume(): Pair<Int, Int> = Pair(
        audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0,
        audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0,
    )

    fun setVolume(level: Int): ActionResult = try {
        audio!!.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
        ActionResult.Success()
    } catch (e: SecurityException) {
        ActionResult.Restricted("Android blocked the volume change (for example, Do Not Disturb is active).")
    } catch (e: Exception) {
        ActionResult.Failed("The volume could not be changed.")
    }
}
