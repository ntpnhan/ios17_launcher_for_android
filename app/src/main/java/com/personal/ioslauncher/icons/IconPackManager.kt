package com.personal.ioslauncher.icons

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.core.content.res.ResourcesCompat
import com.personal.ioslauncher.data.model.IconPackInfo
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Supports standard Android Icon Packs (ADW / Nova / Lawnchair / GO appfilter.xml format).
 */
class IconPackManager(private val context: Context) {

    private var loadedPackage: String = ""
    private var packResources: Resources? = null
    private val componentToDrawable = mutableMapOf<String, String>()

    fun getAvailableIconPacks(): List<IconPackInfo> {
        val pm = context.packageManager
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
            "com.teslacoilsw.launcher.THEME"
        )
        val found = linkedMapOf<String, IconPackInfo>()
        for (action in actions) {
            val resolved = try {
                pm.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
            } catch (_: Exception) {
                emptyList()
            }
            for (ri in resolved) {
                val pkg = ri.activityInfo.packageName
                if (pkg == context.packageName || found.containsKey(pkg)) continue
                val label = ri.loadLabel(pm)?.toString()?.ifBlank { pkg } ?: pkg
                found[pkg] = IconPackInfo(pkg, label)
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun loadPack(packageName: String) {
        if (packageName.isBlank()) {
            loadedPackage = ""
            packResources = null
            componentToDrawable.clear()
            return
        }
        if (packageName == loadedPackage && packResources != null) return

        loadedPackage = packageName
        componentToDrawable.clear()
        val res = try {
            context.packageManager.getResourcesForApplication(packageName)
        } catch (_: Exception) {
            packResources = null
            return
        }
        packResources = res
        parseAppFilter(res, packageName)
    }

    fun getIconDrawable(packageName: String, activityName: String): Drawable? {
        val res = packResources ?: return null
        if (loadedPackage.isBlank()) return null

        val exactKey = "ComponentInfo{$packageName/$activityName}"
        val drawableName = componentToDrawable[exactKey]
            ?: componentToDrawable.entries.firstOrNull {
                it.key.startsWith("ComponentInfo{$packageName/")
            }?.value
            ?: return null

        val resId = res.getIdentifier(drawableName, "drawable", loadedPackage)
        if (resId == 0) return null
        return try {
            ResourcesCompat.getDrawable(res, resId, null)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseAppFilter(res: Resources, pkg: String) {
        // 1) Try res/xml/appfilter.xml
        val xmlId = res.getIdentifier("appfilter", "xml", pkg)
        if (xmlId != 0) {
            try {
                res.getXml(xmlId).use { parser ->
                    readParser(parser)
                }
                if (componentToDrawable.isNotEmpty()) return
            } catch (_: Exception) {
            }
        }
        // 2) Fallback: assets/appfilter.xml
        try {
            res.assets.open("appfilter.xml").use { input ->
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(input, "UTF-8")
                readParser(parser)
            }
        } catch (_: Exception) {
        }
    }

    private fun readParser(parser: XmlPullParser) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    componentToDrawable[component] = drawable
                }
            }
            event = parser.next()
        }
    }
}
