package com.gbz.os.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val Context.gbzDataStore: DataStore<Preferences> by preferencesDataStore(name = "gbz_settings")

enum class GestureAction(val label: String) {
    NONE("Do nothing"),
    OPEN_DRAWER("Open app drawer"),
    OPEN_SEARCH("Open search"),
    OPEN_ASSISTANT("Open GBZ AI"),
    OPEN_CONTROL_CENTER("Open control center"),
    OPEN_PERSONALIZE("Open personalization"),
    EDIT_HOME("Home screen editor");

    companion object {
        fun fromName(name: String?, default: GestureAction): GestureAction =
            entries.firstOrNull { it.name == name } ?: default
    }
}

enum class AnimationLevel(val label: String) {
    OFF("Off (no animation)"), REDUCED("Reduced"), NORMAL("Full");

    companion object {
        fun fromName(name: String?): AnimationLevel = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

enum class ClockStyle(val label: String) {
    LARGE("Large"), COMPACT("Compact"), MINIMAL("Minimal");

    companion object {
        fun fromName(name: String?): ClockStyle = entries.firstOrNull { it.name == name } ?: LARGE
    }
}

enum class DrawerLayout { GRID, LIST;
    companion object {
        fun fromName(name: String?): DrawerLayout = entries.firstOrNull { it.name == name } ?: GRID
    }
}

object WidgetIds {
    const val CLOCK = "clock"
    const val SEARCH = "search"
    const val FAVORITES = "favorites"
    const val BATTERY = "battery"
    const val STORAGE = "storage"
    const val DEVICE = "device"
    const val REMINDERS = "reminders"
    val all = listOf(
        CLOCK to "Clock & date",
        SEARCH to "Search bar",
        FAVORITES to "Favorite apps",
        BATTERY to "Battery",
        STORAGE to "Storage",
        DEVICE to "Device information",
        REMINDERS to "Upcoming reminders",
    )
    val defaults = setOf(CLOCK, SEARCH, FAVORITES, BATTERY, STORAGE, DEVICE, REMINDERS)
}

data class GbzSettings(
    val onboardingDone: Boolean = false,
    val userName: String = "",
    val themeId: String = "midnight",
    val customHue: Float = -1f,
    val animationLevel: AnimationLevel = AnimationLevel.NORMAL,
    val decorativeAnimations: Boolean = true,
    val haptics: Boolean = true,
    val clockStyle: ClockStyle = ClockStyle.LARGE,
    val use24h: Boolean = false,
    val drawerLayout: DrawerLayout = DrawerLayout.GRID,
    val gridColumns: Int = 4,
    val showLabels: Boolean = true,
    val iconScale: Float = 1f,
    val pageCount: Int = 2,
    val defaultPage: Int = 0,
    val widgets: Set<String> = WidgetIds.defaults,
    val wallpaperKind: String = "gradient", // gradient | image | aurora
    val wallpaperGradient: Int = 0,
    val wallpaperDim: Float = 0.25f,
    val wallpaperBlur: Float = 0f,
    val wallpaperZoom: Float = 1f,
    val wallpaperOffsetX: Float = 0.5f,
    val wallpaperVersion: Long = 0L,
    val swipeUp: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDown: GestureAction = GestureAction.OPEN_SEARCH,
    val doubleTap: GestureAction = GestureAction.OPEN_ASSISTANT,
    val longPress: GestureAction = GestureAction.EDIT_HOME,
    val searchHistoryEnabled: Boolean = true,
    val searchNotes: Boolean = true,
    val speakResponses: Boolean = false,
    val tileOrder: List<String> = emptyList(),
    val hiddenTiles: Set<String> = emptySet(),
    val compactTiles: Boolean = false,
    val dockSeeded: Boolean = false,
    val focusMinutes: Int = 25,
    val focusEndsAt: Long = 0L,
    val focusSessionId: Long = 0L,
)

object K {
    val onboardingDone = booleanPreferencesKey("onboarding_done")
    val userName = stringPreferencesKey("user_name")
    val themeId = stringPreferencesKey("theme_id")
    val customHue = floatPreferencesKey("custom_hue")
    val animationLevel = stringPreferencesKey("animation_level")
    val decorativeAnimations = booleanPreferencesKey("decorative_animations")
    val haptics = booleanPreferencesKey("haptics")
    val clockStyle = stringPreferencesKey("clock_style")
    val use24h = booleanPreferencesKey("use_24h")
    val drawerLayout = stringPreferencesKey("drawer_layout")
    val gridColumns = intPreferencesKey("grid_columns")
    val showLabels = booleanPreferencesKey("show_labels")
    val iconScale = floatPreferencesKey("icon_scale")
    val pageCount = intPreferencesKey("page_count")
    val defaultPage = intPreferencesKey("default_page")
    val widgets = stringSetPreferencesKey("widgets")
    val wallpaperKind = stringPreferencesKey("wallpaper_kind")
    val wallpaperGradient = intPreferencesKey("wallpaper_gradient")
    val wallpaperDim = floatPreferencesKey("wallpaper_dim")
    val wallpaperBlur = floatPreferencesKey("wallpaper_blur")
    val wallpaperZoom = floatPreferencesKey("wallpaper_zoom")
    val wallpaperOffsetX = floatPreferencesKey("wallpaper_offset_x")
    val wallpaperVersion = longPreferencesKey("wallpaper_version")
    val swipeUp = stringPreferencesKey("gesture_swipe_up")
    val swipeDown = stringPreferencesKey("gesture_swipe_down")
    val doubleTap = stringPreferencesKey("gesture_double_tap")
    val longPress = stringPreferencesKey("gesture_long_press")
    val searchHistoryEnabled = booleanPreferencesKey("search_history_enabled")
    val searchNotes = booleanPreferencesKey("search_notes")
    val speakResponses = booleanPreferencesKey("speak_responses")
    val tileOrder = stringPreferencesKey("tile_order")
    val hiddenTiles = stringSetPreferencesKey("hidden_tiles")
    val compactTiles = booleanPreferencesKey("compact_tiles")
    val dockSeeded = booleanPreferencesKey("dock_seeded")
    val focusMinutes = intPreferencesKey("focus_minutes")
    val focusEndsAt = longPreferencesKey("focus_ends_at")
    val focusSessionId = longPreferencesKey("focus_session_id")

    /** Keys that are portable between devices and therefore included in backups. */
    val backupKeys: List<Preferences.Key<*>> = listOf(
        userName, themeId, customHue, animationLevel, decorativeAnimations, haptics, clockStyle, use24h,
        drawerLayout, gridColumns, showLabels, iconScale, pageCount, defaultPage, widgets,
        wallpaperKind, wallpaperGradient, wallpaperDim, wallpaperBlur, wallpaperZoom, wallpaperOffsetX,
        swipeUp, swipeDown, doubleTap, longPress, searchHistoryEnabled, searchNotes, speakResponses,
        tileOrder, hiddenTiles, compactTiles, focusMinutes,
    )
}

fun Preferences.toSettings(): GbzSettings {
    val d = GbzSettings()
    return GbzSettings(
        onboardingDone = this[K.onboardingDone] ?: d.onboardingDone,
        userName = this[K.userName] ?: d.userName,
        themeId = this[K.themeId] ?: d.themeId,
        customHue = this[K.customHue] ?: d.customHue,
        animationLevel = AnimationLevel.fromName(this[K.animationLevel]),
        decorativeAnimations = this[K.decorativeAnimations] ?: d.decorativeAnimations,
        haptics = this[K.haptics] ?: d.haptics,
        clockStyle = ClockStyle.fromName(this[K.clockStyle]),
        use24h = this[K.use24h] ?: d.use24h,
        drawerLayout = DrawerLayout.fromName(this[K.drawerLayout]),
        gridColumns = (this[K.gridColumns] ?: d.gridColumns).coerceIn(3, 6),
        showLabels = this[K.showLabels] ?: d.showLabels,
        iconScale = (this[K.iconScale] ?: d.iconScale).coerceIn(0.7f, 1.3f),
        pageCount = (this[K.pageCount] ?: d.pageCount).coerceIn(1, 3),
        defaultPage = (this[K.defaultPage] ?: d.defaultPage).coerceIn(0, 2),
        widgets = this[K.widgets] ?: d.widgets,
        wallpaperKind = this[K.wallpaperKind] ?: d.wallpaperKind,
        wallpaperGradient = this[K.wallpaperGradient] ?: d.wallpaperGradient,
        wallpaperDim = (this[K.wallpaperDim] ?: d.wallpaperDim).coerceIn(0f, 0.9f),
        wallpaperBlur = (this[K.wallpaperBlur] ?: d.wallpaperBlur).coerceIn(0f, 30f),
        wallpaperZoom = (this[K.wallpaperZoom] ?: d.wallpaperZoom).coerceIn(1f, 2.5f),
        wallpaperOffsetX = (this[K.wallpaperOffsetX] ?: d.wallpaperOffsetX).coerceIn(0f, 1f),
        wallpaperVersion = this[K.wallpaperVersion] ?: d.wallpaperVersion,
        swipeUp = GestureAction.fromName(this[K.swipeUp], d.swipeUp),
        swipeDown = GestureAction.fromName(this[K.swipeDown], d.swipeDown),
        doubleTap = GestureAction.fromName(this[K.doubleTap], d.doubleTap),
        longPress = GestureAction.fromName(this[K.longPress], d.longPress),
        searchHistoryEnabled = this[K.searchHistoryEnabled] ?: d.searchHistoryEnabled,
        searchNotes = this[K.searchNotes] ?: d.searchNotes,
        speakResponses = this[K.speakResponses] ?: d.speakResponses,
        tileOrder = (this[K.tileOrder] ?: "").split(',').filter { it.isNotBlank() },
        hiddenTiles = this[K.hiddenTiles] ?: d.hiddenTiles,
        compactTiles = this[K.compactTiles] ?: d.compactTiles,
        dockSeeded = this[K.dockSeeded] ?: d.dockSeeded,
        focusMinutes = (this[K.focusMinutes] ?: d.focusMinutes).coerceIn(1, 180),
        focusEndsAt = this[K.focusEndsAt] ?: 0L,
        focusSessionId = this[K.focusSessionId] ?: 0L,
    )
}

/** Wraps DataStore. All writes go through [put]/[edit] and are launched on the application scope. */
class SettingsRepository(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.gbzDataStore

    val settings: Flow<GbzSettings> = store.data
        .catch { emit(emptyPreferences()) } // corrupted/unreadable store => safe defaults
        .map { it.toSettings() }

    suspend fun current(): GbzSettings = settings.firstValue()

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }

    suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit { block(it) }
    }

    /** Fire-and-forget write that survives the calling composable leaving composition. */
    fun <T> put(key: Preferences.Key<T>, value: T) {
        scope.launch { runCatching { set(key, value) } }
    }

    fun putAll(block: (MutablePreferences) -> Unit) {
        scope.launch { runCatching { edit(block) } }
    }

    suspend fun resetAppearance() {
        store.edit { p ->
            K.backupKeys.forEach { p.remove(it) }
        }
    }

    // ---- backup support -------------------------------------------------------------------

    suspend fun exportJson(): JSONArray {
        val prefs = store.data.firstValue()
        val arr = JSONArray()
        for (key in K.backupKeys) {
            val value = prefs[key] ?: continue
            val o = JSONObject().put("key", key.name)
            when (value) {
                is Boolean -> o.put("type", "b").put("value", value)
                is Int -> o.put("type", "i").put("value", value)
                is Long -> o.put("type", "l").put("value", value)
                is Float -> o.put("type", "f").put("value", value.toDouble())
                is String -> o.put("type", "s").put("value", value)
                is Set<*> -> o.put("type", "ss").put("value", JSONArray(value.map { it.toString() }))
                else -> continue
            }
            arr.put(o)
        }
        return arr
    }

    /** Only whitelisted keys are applied; unknown or mistyped entries are ignored. Returns the applied count. */
    suspend fun importJson(arr: JSONArray): Int {
        var applied = 0
        store.edit { p ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("key")
                val key = K.backupKeys.firstOrNull { it.name == name } ?: continue
                try {
                    when (o.optString("type")) {
                        "b" -> (key as? Preferences.Key<Boolean>)?.let { p[it] = o.getBoolean("value"); applied++ }
                        "i" -> (key as? Preferences.Key<Int>)?.let { p[it] = o.getInt("value"); applied++ }
                        "l" -> (key as? Preferences.Key<Long>)?.let { p[it] = o.getLong("value"); applied++ }
                        "f" -> (key as? Preferences.Key<Float>)?.let { p[it] = o.getDouble("value").toFloat(); applied++ }
                        "s" -> (key as? Preferences.Key<String>)?.let { p[it] = o.getString("value"); applied++ }
                        "ss" -> (key as? Preferences.Key<Set<String>>)?.let {
                            val a = o.getJSONArray("value")
                            p[it] = (0 until a.length()).map { idx -> a.getString(idx) }.toSet(); applied++
                        }
                    }
                } catch (_: Exception) {
                    // ignore malformed entry
                }
            }
        }
        return applied
    }
}

private suspend fun <T> Flow<T>.firstValue(): T = this.first()
