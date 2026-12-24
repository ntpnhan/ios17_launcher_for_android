package com.personal.ioslauncher.data.repo

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import com.personal.ioslauncher.data.model.LauncherSettings
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val defaultLowRam: Boolean = detectLowRamDevice(context.applicationContext)

    fun loadSettings(): LauncherSettings {
        return LauncherSettings(
            gridColumns = prefs.getInt(KEY_GRID_COLS, 4).coerceIn(4, 5),
            gridRows = prefs.getInt(KEY_GRID_ROWS, 6).coerceIn(5, 6),
            showLabels = prefs.getBoolean(KEY_SHOW_LABELS, true),
            useBuiltInIcons = prefs.getBoolean(KEY_USE_BUILTIN_ICONS, true),
            squircleMask = prefs.getBoolean(KEY_SQUIRCLE_MASK, true),
            iconPackPackage = prefs.getString(KEY_ICON_PACK, "") ?: "",
            lockLayout = prefs.getBoolean(KEY_LOCK_LAYOUT, false),
            lowRamMode = prefs.getBoolean(KEY_LOW_RAM_MODE, defaultLowRam),
            showClockSecondHand = prefs.getBoolean(KEY_CLOCK_SECONDS, false),
            darkGlassTheme = prefs.getBoolean(KEY_DARK_GLASS, false),
            enableTodayView = prefs.getBoolean(KEY_TODAY_VIEW, true),
            showNotificationBadges = prefs.getBoolean(KEY_NOTIFICATION_BADGES, true),
            enableTopEdgeOverlay = prefs.getBoolean(KEY_TOP_EDGE_OVERLAY, false)
        )
    }

    fun saveSettings(settings: LauncherSettings) {
        prefs.edit()
            .putInt(KEY_GRID_COLS, settings.gridColumns)
            .putInt(KEY_GRID_ROWS, settings.gridRows)
            .putBoolean(KEY_SHOW_LABELS, settings.showLabels)
            .putBoolean(KEY_USE_BUILTIN_ICONS, settings.useBuiltInIcons)
            .putBoolean(KEY_SQUIRCLE_MASK, settings.squircleMask)
            .putString(KEY_ICON_PACK, settings.iconPackPackage)
            .putBoolean(KEY_LOCK_LAYOUT, settings.lockLayout)
            .putBoolean(KEY_LOW_RAM_MODE, settings.lowRamMode)
            .putBoolean(KEY_CLOCK_SECONDS, settings.showClockSecondHand)
            .putBoolean(KEY_DARK_GLASS, settings.darkGlassTheme)
            .putBoolean(KEY_TODAY_VIEW, settings.enableTodayView)
            .putBoolean(KEY_NOTIFICATION_BADGES, settings.showNotificationBadges)
            .putBoolean(KEY_TOP_EDGE_OVERLAY, settings.enableTopEdgeOverlay)
            .apply()
    }

    fun getQuickNote(): String {
        return prefs.getString(KEY_QUICK_NOTE, DEFAULT_NOTE) ?: DEFAULT_NOTE
    }

    fun setQuickNote(note: String) {
        prefs.edit().putString(KEY_QUICK_NOTE, note.trim()).apply()
    }

    fun getHiddenApps(): Set<String> {
        return prefs.getStringSet(KEY_HIDDEN_APPS, emptySet())?.toSet() ?: emptySet()
    }

    fun setAppHidden(componentKey: String, hidden: Boolean) {
        val current = getHiddenApps().toMutableSet()
        if (hidden) current.add(componentKey) else current.remove(componentKey)
        prefs.edit().putStringSet(KEY_HIDDEN_APPS, current).apply()
    }

    fun getCustomLabels(): Map<String, String> {
        val raw = prefs.getString(KEY_CUSTOM_LABELS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k, "")
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun setCustomLabel(componentKey: String, label: String?) {
        val current = getCustomLabels().toMutableMap()
        if (label.isNullOrBlank()) {
            current.remove(componentKey)
        } else {
            current[componentKey] = label.trim()
        }
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_CUSTOM_LABELS, obj.toString()).apply()
    }

    fun getRecentApps(): List<String> {
        val raw = prefs.getString(KEY_RECENT_APPS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordRecentApp(componentKey: String) {
        val list = getRecentApps().toMutableList()
        list.remove(componentKey)
        list.add(0, componentKey)
        val trimmed = list.take(8)
        val arr = JSONArray()
        trimmed.forEach { arr.put(it) }
        prefs.edit().putString(KEY_RECENT_APPS, arr.toString()).apply()
    }

    fun isDetectedLowRam(): Boolean = defaultLowRam

    companion object {
        private const val PREFS_NAME = "ios_launcher_prefs"
        private const val KEY_GRID_COLS = "grid_columns"
        private const val KEY_GRID_ROWS = "grid_rows"
        private const val KEY_SHOW_LABELS = "show_labels"
        private const val KEY_USE_BUILTIN_ICONS = "use_builtin_icons"
        private const val KEY_SQUIRCLE_MASK = "squircle_mask"
        private const val KEY_ICON_PACK = "icon_pack_package"
        private const val KEY_LOCK_LAYOUT = "lock_layout"
        private const val KEY_LOW_RAM_MODE = "low_ram_mode"
        private const val KEY_CLOCK_SECONDS = "show_clock_second_hand"
        private const val KEY_DARK_GLASS = "dark_glass_theme"
        private const val KEY_TODAY_VIEW = "enable_today_view"
        private const val KEY_NOTIFICATION_BADGES = "show_notification_badges"
        private const val KEY_TOP_EDGE_OVERLAY = "enable_top_edge_overlay"
        private const val KEY_QUICK_NOTE = "quick_note_text"
        private const val KEY_HIDDEN_APPS = "hidden_apps"
        private const val KEY_CUSTOM_LABELS = "custom_labels"
        private const val KEY_RECENT_APPS = "recent_apps"
        private const val DEFAULT_NOTE = "Chạm vào đây để viết ghi chú nhanh…"

        fun detectLowRamDevice(context: Context): Boolean {
            return try {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    ?: return false
                if (am.isLowRamDevice) return true
                val info = ActivityManager.MemoryInfo()
                am.getMemoryInfo(info)
                // Vsmart Joy 3 (2GB/3GB/4GB) -> enable low-RAM optimizations by default for <= 3.5 GB
                info.totalMem <= 3_500L * 1024L * 1024L
            } catch (_: Exception) {
                false
            }
        }
    }
}
