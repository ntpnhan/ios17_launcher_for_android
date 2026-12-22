package com.personal.ioslauncher.data.repo

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import com.personal.ioslauncher.data.model.AppCategory
import com.personal.ioslauncher.data.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(
    private val context: Context,
    private val settingsStore: SettingsStore
) {
    private val launcherApps: LauncherApps? =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val packageManager: PackageManager = context.packageManager

    @Volatile
    private var cachedApps: List<AppInfo> = emptyList()

    private val appMap = mutableMapOf<String, AppInfo>()
    private val activityInfoMap = mutableMapOf<String, LauncherActivityInfo>()

    suspend fun loadApps(includeHidden: Boolean = false): List<AppInfo> =
        withContext(Dispatchers.IO) {
            val ownPackage = context.packageName
            val customLabels = settingsStore.getCustomLabels()
            val hidden = settingsStore.getHiddenApps()
            val loaded = mutableListOf<AppInfo>()
            val newActivityMap = mutableMapOf<String, LauncherActivityInfo>()

            val userHandle = Process.myUserHandle()
            val activities = try {
                launcherApps?.getActivityList(null, userHandle) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }

            if (activities.isNotEmpty()) {
                for (info in activities) {
                    val pkg = info.componentName.packageName
                    if (pkg == ownPackage) continue
                    val cls = info.componentName.className
                    val key = "$pkg/$cls"
                    val baseLabel = info.label?.toString()?.ifBlank { pkg } ?: pkg
                    val label = customLabels[key]?.takeIf { it.isNotBlank() } ?: baseLabel
                    val category = categorize(pkg, info.applicationInfo)
                    loaded.add(AppInfo(pkg, cls, label, key, category))
                    newActivityMap[key] = info
                }
            } else {
                // Fallback for older/quirky OEM ROMs
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolveInfos = packageManager.queryIntentActivities(intent, 0)
                for (ri in resolveInfos) {
                    val pkg = ri.activityInfo.packageName
                    if (pkg == ownPackage) continue
                    val cls = ri.activityInfo.name
                    val key = "$pkg/$cls"
                    val baseLabel = ri.loadLabel(packageManager).toString().ifBlank { pkg }
                    val label = customLabels[key]?.takeIf { it.isNotBlank() } ?: baseLabel
                    val category = categorize(pkg, ri.activityInfo.applicationInfo)
                    loaded.add(AppInfo(pkg, cls, label, key, category))
                }
            }

            val sorted = loaded
                .distinctBy { it.componentKey }
                .sortedBy { it.label.lowercase() }

            synchronized(this@AppRepository) {
                cachedApps = sorted
                appMap.clear()
                sorted.forEach { appMap[it.componentKey] = it }
                activityInfoMap.clear()
                activityInfoMap.putAll(newActivityMap)
            }

            if (includeHidden) sorted else sorted.filter { it.componentKey !in hidden }
        }

    fun getAllCachedApps(): List<AppInfo> = cachedApps

    fun getVisibleCachedApps(): List<AppInfo> {
        val hidden = settingsStore.getHiddenApps()
        return cachedApps.filter { it.componentKey !in hidden }
    }

    fun getApp(componentKey: String): AppInfo? = synchronized(this) { appMap[componentKey] }

    fun getRawIcon(componentKey: String, densityDpi: Int): Drawable? {
        val info = synchronized(this) { activityInfoMap[componentKey] }
        if (info != null) {
            return try {
                info.getBadgedIcon(densityDpi)
            } catch (_: Exception) {
                null
            }
        }
        val parts = componentKey.split("/")
        if (parts.size == 2) {
            return try {
                packageManager.getActivityIcon(ComponentName(parts[0], parts[1]))
            } catch (_: Exception) {
                try {
                    packageManager.getApplicationIcon(parts[0])
                } catch (_: Exception) {
                    null
                }
            }
        }
        return null
    }

    fun launchApp(app: AppInfo): Boolean {
        return try {
            settingsStore.recordRecentApp(app.componentKey)
            val component = ComponentName(app.packageName, app.activityName)
            if (launcherApps != null) {
                launcherApps.startMainActivity(component, Process.myUserHandle(), null, null)
            } else {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    this.component = component
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }
                context.startActivity(intent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppInfo(packageName: String) {
        try {
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun uninstallApp(packageName: String) {
        try {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun registerPackageCallback(callback: LauncherApps.Callback) {
        try {
            launcherApps?.registerCallback(callback)
        } catch (_: Exception) {
        }
    }

    fun unregisterPackageCallback(callback: LauncherApps.Callback) {
        try {
            launcherApps?.unregisterCallback(callback)
        } catch (_: Exception) {
        }
    }

    private fun categorize(pkg: String, appInfo: ApplicationInfo?): AppCategory {
        val lower = pkg.lowercase()

        // Vietnamese & popular app heuristics
        when {
            lower.contains("zalo") || lower.contains("facebook") || lower.contains("orca") ||
                lower.contains("instagram") || lower.contains("threads") || lower.contains("telegram") ||
                lower.contains("whatsapp") || lower.contains("viber") || lower.contains("discord") ||
                lower.contains("twitter") || lower.contains("snapchat") || lower.contains("messenger") ->
                return AppCategory.SOCIAL

            lower.contains("momo") || lower.contains("zalopay") || lower.contains("vnpay") ||
                lower.contains("vietcombank") || lower.contains("techcombank") || lower.contains("mbmobile") ||
                lower.contains("bidv") || lower.contains("agribank") || lower.contains("tpbank") ||
                lower.contains("vpbank") || lower.contains("acb") || lower.contains("banking") ||
                lower.contains("bank") || lower.contains("wallet") || lower.contains("finance") ->
                return AppCategory.FINANCE

            lower.contains("shopee") || lower.contains("lazada") || lower.contains("tiki") ||
                lower.contains("sendo") || lower.contains("amazon") || lower.contains("bachhoaxanh") ||
                lower.contains("shop") ->
                return AppCategory.SHOPPING

            lower.contains("youtube") || lower.contains("tiktok") || lower.contains("netflix") ||
                lower.contains("spotify") || lower.contains("zingmp3") || lower.contains("nhaccuatui") ||
                lower.contains("fptplay") || lower.contains("vieon") || lower.contains("music") ||
                lower.contains("video") || lower.contains("player") || lower.contains("radio") ->
                return AppCategory.ENTERTAINMENT

            lower.contains("grab") || lower.contains("be.app") || lower.contains("gojek") ||
                lower.contains("maps") || lower.contains("busmap") || lower.contains("weather") ||
                lower.contains("camera") || lower.contains("gallery") || lower.contains("photos") ||
                lower.contains("clock") || lower.contains("calendar") || lower.contains("calculator") ||
                lower.contains("dialer") || lower.contains("contacts") || lower.contains("mms") ||
                lower.contains("messaging") || lower.contains("telecom") ->
                return AppCategory.UTILITIES

            lower.contains("docs") || lower.contains("sheets") || lower.contains("drive") ||
                lower.contains("gmail") || lower.contains("mail") || lower.contains("outlook") ||
                lower.contains("office") || lower.contains("word") || lower.contains("excel") ||
                lower.contains("notes") || lower.contains("keep") || lower.contains("zoom") ||
                lower.contains("meet") || lower.contains("teams") ->
                return AppCategory.PRODUCTIVITY

            lower.contains("settings") || lower.contains("vsmart") || lower.contains("vinsmart") ||
                lower.contains("android.vending") || lower.contains("filemanager") ||
                lower.contains("documentsui") || lower.contains("security") ->
                return AppCategory.SYSTEM

            lower.contains("chrome") || lower.contains("browser") || lower.contains("coccoc") ||
                lower.contains("firefox") || lower.contains("translate") || lower.contains("scanner") ->
                return AppCategory.TOOLS
        }

        if (appInfo != null) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.ENTERTAINMENT
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_MAPS -> return AppCategory.UTILITIES
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.TOOLS
            }
            if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) {
                return AppCategory.SYSTEM
            }
        }

        return AppCategory.OTHER
    }

    @Suppress("UNUSED_PARAMETER")
    fun isPackageInstalled(pkg: String, user: UserHandle): Boolean {
        return try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
    }
}
