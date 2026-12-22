package com.personal.ioslauncher.icons

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.core.content.ContextCompat
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.repo.AppRepository
import com.personal.ioslauncher.data.repo.SettingsStore
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Calendar

class IconCacheManager(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val iconPackManager: IconPackManager
) {
    private val customIconsDir = File(context.applicationContext.filesDir, "custom_icons").apply {
        if (!exists()) mkdirs()
    }

    private val maxCacheBytes: Int = run {
        val maxMem = Runtime.getRuntime().maxMemory().toInt()
        val isLowRam = settingsStore.isDetectedLowRam()
        val cap = if (isLowRam) 10 * 1024 * 1024 else 20 * 1024 * 1024
        (maxMem / 12).coerceIn(4 * 1024 * 1024, cap)
    }

    private val cache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun getIcon(app: AppInfo, appRepository: AppRepository, sizePx: Int): Bitmap {
        val settings = settingsStore.loadSettings()
        val builtInKey = BuiltInIconMapper.resolveKey(app.packageName, app.activityName, app.label)
        val isDynamic = settings.useBuiltInIcons &&
            (builtInKey == BuiltInIconMapper.KEY_DYNAMIC_CALENDAR ||
                builtInKey == BuiltInIconMapper.KEY_DYNAMIC_CLOCK)

        val cacheKey = buildString {
            append(app.componentKey)
            append('|').append(sizePx)
            append('|').append(settings.squircleMask)
            append('|').append(settings.useBuiltInIcons)
            append('|').append(settings.iconPackPackage)
            if (isDynamic) {
                val cal = Calendar.getInstance()
                append('|').append(cal.get(Calendar.DAY_OF_YEAR))
                if (builtInKey == BuiltInIconMapper.KEY_DYNAMIC_CLOCK) {
                    append(':').append(cal.get(Calendar.HOUR_OF_DAY))
                    append(':').append(cal.get(Calendar.MINUTE))
                    if (settings.showClockSecondHand) append(':').append(cal.get(Calendar.SECOND))
                }
            }
        }

        cache.get(cacheKey)?.let { return it }

        val rendered = renderIcon(app, appRepository, sizePx, builtInKey)
        cache.put(cacheKey, rendered)
        return rendered
    }

    private fun renderIcon(
        app: AppInfo,
        appRepository: AppRepository,
        sizePx: Int,
        builtInKey: String?
    ): Bitmap {
        val settings = settingsStore.loadSettings()
        val applySquircle = settings.squircleMask

        // Layer 4: User custom image from Gallery
        getCustomIconFile(app.componentKey).takeIf { it.exists() }?.let { file ->
            try {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    val drawable = android.graphics.drawable.BitmapDrawable(context.resources, bmp)
                    return SquircleIconProcessor.render(drawable, sizePx, applySquircle)
                }
            } catch (_: Exception) {
            }
        }

        // Layer 3: External Icon Pack
        if (settings.iconPackPackage.isNotEmpty()) {
            iconPackManager.loadPack(settings.iconPackPackage)
            iconPackManager.getIconDrawable(app.packageName, app.activityName)?.let { packDrawable ->
                return SquircleIconProcessor.render(packDrawable, sizePx, applySquircle)
            }
        }

        // Layer 2: Built-in iOS vector icons & dynamic Clock / Calendar
        if (settings.useBuiltInIcons && builtInKey != null) {
            when (builtInKey) {
                BuiltInIconMapper.KEY_DYNAMIC_CALENDAR ->
                    return DynamicIconRenderer.renderCalendarIcon(sizePx, applySquircle)
                BuiltInIconMapper.KEY_DYNAMIC_CLOCK ->
                    return DynamicIconRenderer.renderClockIcon(
                        sizePx,
                        settings.showClockSecondHand,
                        applySquircle
                    )
                else -> {
                    val resId = builtInDrawableRes(builtInKey)
                    if (resId != 0) {
                        ContextCompat.getDrawable(context, resId)?.let { vec ->
                            return SquircleIconProcessor.render(vec, sizePx, applySquircle)
                        }
                    }
                }
            }
        }

        // Layer 1: System app icon + optional squircle frame
        val density = context.resources.displayMetrics.densityDpi
        val raw = appRepository.getRawIcon(app.componentKey, density)
            ?: ContextCompat.getDrawable(context, android.R.drawable.sym_def_app_icon)!!
        return SquircleIconProcessor.render(raw, sizePx, applySquircle)
    }

    fun saveCustomIcon(componentKey: String, uri: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            val raw = input.use { BitmapFactory.decodeStream(it) } ?: return false
            val scaled = Bitmap.createScaledBitmap(raw, 192, 192, true)
            val target = getCustomIconFile(componentKey)
            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            if (scaled !== raw) raw.recycle()
            scaled.recycle()
            clearCache()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun removeCustomIcon(componentKey: String) {
        val file = getCustomIconFile(componentKey)
        if (file.exists()) file.delete()
        clearCache()
    }

    fun hasCustomIcon(componentKey: String): Boolean = getCustomIconFile(componentKey).exists()

    fun clearCache() {
        cache.evictAll()
    }

    fun trimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            cache.evictAll()
        } else {
            cache.trimToSize(maxCacheBytes / 2)
        }
    }

    private fun getCustomIconFile(componentKey: String): File {
        val md = MessageDigest.getInstance("SHA-1")
        val hash = md.digest(componentKey.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(customIconsDir, "$hash.png")
    }

    private fun builtInDrawableRes(key: String): Int = when (key) {
        BuiltInIconMapper.KEY_PHONE -> R.drawable.ic_ios_phone
        BuiltInIconMapper.KEY_MESSAGES -> R.drawable.ic_ios_messages
        BuiltInIconMapper.KEY_CONTACTS -> R.drawable.ic_ios_contacts
        BuiltInIconMapper.KEY_CAMERA -> R.drawable.ic_ios_camera
        BuiltInIconMapper.KEY_GALLERY -> R.drawable.ic_ios_gallery
        BuiltInIconMapper.KEY_SETTINGS -> R.drawable.ic_ios_settings
        BuiltInIconMapper.KEY_CALCULATOR -> R.drawable.ic_ios_calculator
        BuiltInIconMapper.KEY_NOTES -> R.drawable.ic_ios_notes
        BuiltInIconMapper.KEY_BROWSER -> R.drawable.ic_ios_browser
        BuiltInIconMapper.KEY_MAPS -> R.drawable.ic_ios_maps
        BuiltInIconMapper.KEY_MUSIC -> R.drawable.ic_ios_music
        BuiltInIconMapper.KEY_WEATHER -> R.drawable.ic_ios_weather
        BuiltInIconMapper.KEY_FILES -> R.drawable.ic_ios_files
        BuiltInIconMapper.KEY_STORE -> R.drawable.ic_ios_store
        BuiltInIconMapper.KEY_MAIL -> R.drawable.ic_ios_mail
        BuiltInIconMapper.KEY_RECORDER -> R.drawable.ic_ios_recorder
        else -> 0
    }
}
