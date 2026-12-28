package com.gbz.os.core.platform

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppInfo(
    val label: String,
    val packageName: String,
    val className: String,
    val installTime: Long = 0L,
    val isSystem: Boolean = false,
) {
    val component: ComponentName get() = ComponentName(packageName, className)
    val key: String get() = "$packageName/$className"
}

/** Byte-bounded LRU cache so icons are decoded once and memory stays predictable on low-RAM devices. */
class IconCache(maxBytes: Int) {
    private val cache = object : LruCache<String, ImageBitmap>(maxBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bmp: ImageBitmap) { cache.put(key, bmp) }
    fun clearPackage(pkg: String) {
        cache.snapshot().keys.filter { it.startsWith("$pkg/") }.forEach { cache.remove(it) }
    }
}

/**
 * Discovers launchable apps via the official LauncherApps API (no QUERY_ALL_PACKAGES needed) and
 * keeps the list current by listening to LauncherApps package callbacks.
 */
class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    private val launcherApps: LauncherApps? = context.getSystemService(LauncherApps::class.java)
    private val me: UserHandle = Process.myUserHandle()

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)
    private var started = false

    val iconCache = IconCache((Runtime.getRuntime().maxMemory() / 12).toInt().coerceIn(2 * 1024 * 1024, 48 * 1024 * 1024))

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = onChanged(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = onChanged(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = onChanged(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = onChanged(null)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = onChanged(null)
    }

    private fun onChanged(pkg: String?) {
        if (pkg != null) iconCache.clearPackage(pkg)
        refresh()
    }

    fun start() {
        if (started) return
        started = true
        scope.launch {
            for (r in refreshRequests) {
                delay(250) // debounce bursts of package events
                load()
            }
        }
        try {
            launcherApps?.registerCallback(callback, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            _error.value = "Package change notifications are unavailable on this device."
        }
        refresh()
    }

    fun refresh() {
        refreshRequests.trySend(Unit)
    }

    private suspend fun load() = withContext(Dispatchers.Default) {
        try {
            val la = launcherApps ?: run {
                _error.value = "This device does not expose the launcher apps service."
                _loaded.value = true
                return@withContext
            }
            val list = la.getActivityList(null, me).mapNotNull { info ->
                runCatching {
                    AppInfo(
                        label = info.label?.toString().orEmpty().ifBlank { info.applicationInfo.packageName },
                        packageName = info.applicationInfo.packageName,
                        className = info.componentName.className,
                        installTime = info.firstInstallTime,
                        isSystem = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                    )
                }.getOrNull()
            }.filter { it.packageName != context.packageName }
                .distinctBy { it.key }
                .sortedBy { it.label.lowercase() }
            _apps.value = list
            _error.value = null
        } catch (e: Throwable) {
            _error.value = "Could not read the installed apps list."
        } finally {
            _loaded.value = true
        }
    }

    fun cachedIcon(app: AppInfo): ImageBitmap? = iconCache.get(app.key)

    suspend fun loadIcon(app: AppInfo): ImageBitmap? {
        iconCache.get(app.key)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val drawable = launcherApps?.getActivityList(app.packageName, me)
                    ?.firstOrNull { it.componentName == app.component }
                    ?.getBadgedIcon(0)
                    ?: context.packageManager.getApplicationIcon(app.packageName)
                val bmp = drawable.toBitmap(144, 144).asImageBitmap()
                iconCache.put(app.key, bmp)
                bmp
            } catch (e: Throwable) {
                null
            }
        }
    }

    fun find(packageName: String): AppInfo? = _apps.value.firstOrNull { it.packageName == packageName }

    fun launch(app: AppInfo): ActionResult = try {
        val la = launcherApps ?: throw IllegalStateException("no launcher service")
        la.startMainActivity(app.component, me, null, null)
        ActionResult.Success("Opened ${app.label}")
    } catch (e: ActivityNotFoundException) {
        refresh()
        ActionResult.NotFound("${app.label} can no longer be opened. It may have been removed or disabled.")
    } catch (e: SecurityException) {
        refresh()
        ActionResult.Restricted("Android blocked ${app.label} from being launched (it may be suspended or restricted).")
    } catch (e: Exception) {
        ActionResult.Failed("Could not open ${app.label}.")
    }
}
