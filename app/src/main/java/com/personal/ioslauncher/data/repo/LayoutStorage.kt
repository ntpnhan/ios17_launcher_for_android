package com.personal.ioslauncher.data.repo

import android.content.Context
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.model.HomeItem
import com.personal.ioslauncher.data.model.HomePage
import com.personal.ioslauncher.data.model.LauncherLayout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class LayoutStorage(private val file: File) {

    constructor(context: Context) : this(File(context.applicationContext.filesDir, FILE_NAME))

    fun loadLayout(): LauncherLayout? {
        if (!file.exists()) return null
        return try {
            val text = file.readText(Charsets.UTF_8)
            fromJson(text)
        } catch (_: Exception) {
            null
        }
    }

    fun saveLayout(layout: LauncherLayout) {
        try {
            val json = toJson(layout)
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(json, Charsets.UTF_8)
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        } catch (_: Exception) {
            // Keep running safely on IO error
        }
    }

    fun deleteLayout() {
        if (file.exists()) file.delete()
    }

    companion object {
        private const val FILE_NAME = "launcher_layout.json"

        fun toJson(layout: LauncherLayout): String {
            val root = JSONObject()
            val dockArr = JSONArray()
            layout.dockKeys.forEach { dockArr.put(it) }
            root.put("dock", dockArr)

            val pagesArr = JSONArray()
            layout.pages.forEachIndexed { pageIndex, page ->
                val pageObj = JSONObject()
                pageObj.put("index", pageIndex)
                val itemsArr = JSONArray()
                page.items.forEach { item ->
                    val itemObj = JSONObject()
                    itemObj.put("id", item.id)
                    itemObj.put("x", item.cellX)
                    itemObj.put("y", item.cellY)
                    itemObj.put("spanX", item.spanX)
                    itemObj.put("spanY", item.spanY)
                    when (item) {
                        is HomeItem.AppShortcut -> {
                            itemObj.put("type", "app")
                            itemObj.put("key", item.componentKey)
                        }
                        is HomeItem.FolderItem -> {
                            itemObj.put("type", "folder")
                            itemObj.put("title", item.title)
                            val keysArr = JSONArray()
                            item.appKeys.forEach { keysArr.put(it) }
                            itemObj.put("keys", keysArr)
                        }
                        is HomeItem.WidgetItem -> {
                            itemObj.put("type", "widget")
                            itemObj.put("widgetId", item.appWidgetId)
                            itemObj.put("provider", item.providerComponent)
                        }
                    }
                    itemsArr.put(itemObj)
                }
                pageObj.put("items", itemsArr)
                pagesArr.put(pageObj)
            }
            root.put("pages", pagesArr)
            return root.toString()
        }

        fun fromJson(json: String): LauncherLayout {
            val root = JSONObject(json)
            val dock = mutableListOf<String>()
            val dockArr = root.optJSONArray("dock")
            if (dockArr != null) {
                for (i in 0 until dockArr.length()) {
                    val key = dockArr.optString(i)
                    if (key.isNotEmpty()) dock.add(key)
                }
            }

            val pages = mutableListOf<HomePage>()
            val pagesArr = root.optJSONArray("pages")
            if (pagesArr != null) {
                for (p in 0 until pagesArr.length()) {
                    val pageObj = pagesArr.optJSONObject(p) ?: continue
                    val items = mutableListOf<HomeItem>()
                    val itemsArr = pageObj.optJSONArray("items")
                    if (itemsArr != null) {
                        for (i in 0 until itemsArr.length()) {
                            val obj = itemsArr.optJSONObject(i) ?: continue
                            val id = obj.optString("id", UUID.randomUUID().toString())
                            val x = obj.optInt("x", 0)
                            val y = obj.optInt("y", 0)
                            val spanX = obj.optInt("spanX", 1).coerceAtLeast(1)
                            val spanY = obj.optInt("spanY", 1).coerceAtLeast(1)
                            when (obj.optString("type")) {
                                "app" -> {
                                    val key = obj.optString("key")
                                    if (key.isNotEmpty()) {
                                        items.add(HomeItem.AppShortcut(id, key, x, y, spanX, spanY))
                                    }
                                }
                                "folder" -> {
                                    val title = obj.optString("title", "Thư mục")
                                    val keysArr = obj.optJSONArray("keys")
                                    val keys = mutableListOf<String>()
                                    if (keysArr != null) {
                                        for (k in 0 until keysArr.length()) {
                                            val appKey = keysArr.optString(k)
                                            if (appKey.isNotEmpty()) keys.add(appKey)
                                        }
                                    }
                                    if (keys.isNotEmpty()) {
                                        items.add(HomeItem.FolderItem(id, title, keys, x, y, spanX, spanY))
                                    }
                                }
                                "widget" -> {
                                    val widgetId = obj.optInt("widgetId", -1)
                                    val provider = obj.optString("provider")
                                    if (widgetId >= 0) {
                                        items.add(
                                            HomeItem.WidgetItem(id, widgetId, provider, x, y, spanX, spanY)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    pages.add(HomePage(index = p, items = items))
                }
            }
            if (pages.isEmpty()) {
                pages.add(HomePage(index = 0))
            }
            return LauncherLayout(pages = pages, dockKeys = dock)
        }

        fun buildDefaultLayout(apps: List<AppInfo>, cols: Int, rows: Int): LauncherLayout {
            val dockCandidates = listOf(
                listOf("dialer", "phone", "telecom"),
                listOf("messaging", "mms", "sms", "messages"),
                listOf("chrome", "browser", "firefox", "edge", "samsungbrowser"),
                listOf("camera", "cam")
            )
            val dockKeys = mutableListOf<String>()
            val usedKeys = mutableSetOf<String>()

            for (patterns in dockCandidates) {
                val match = apps.firstOrNull { app ->
                    app.componentKey !in usedKeys && patterns.any { pat ->
                        app.packageName.lowercase().contains(pat) ||
                            app.label.lowercase().contains(pat)
                    }
                }
                if (match != null && dockKeys.size < 4) {
                    dockKeys.add(match.componentKey)
                    usedKeys.add(match.componentKey)
                }
            }

            // Fill remaining dock slots if needed
            for (app in apps) {
                if (dockKeys.size >= 4) break
                if (app.componentKey !in usedKeys) {
                    dockKeys.add(app.componentKey)
                    usedKeys.add(app.componentKey)
                }
            }

            val remaining = apps.filter { it.componentKey !in usedKeys }
            val pageCapacity = (cols * rows).coerceAtLeast(1)
            val pages = mutableListOf<HomePage>()
            if (remaining.isEmpty()) {
                pages.add(HomePage(0))
            } else {
                remaining.chunked(pageCapacity).forEachIndexed { pageIndex, chunk ->
                    val items = mutableListOf<HomeItem>()
                    chunk.forEachIndexed { idx, app ->
                        val x = idx % cols
                        val y = idx / cols
                        items.add(
                            HomeItem.AppShortcut(
                                id = UUID.randomUUID().toString(),
                                componentKey = app.componentKey,
                                cellX = x,
                                cellY = y
                            )
                        )
                    }
                    pages.add(HomePage(pageIndex, items))
                }
            }

            return LauncherLayout(pages = pages, dockKeys = dockKeys)
        }
    }
}
