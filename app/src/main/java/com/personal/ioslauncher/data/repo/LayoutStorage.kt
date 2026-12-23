package com.personal.ioslauncher.data.repo

import android.content.Context
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.model.HomeItem
import com.personal.ioslauncher.data.model.HomePage
import com.personal.ioslauncher.data.model.IOSWidgetType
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
                        is HomeItem.BuiltInWidgetItem -> {
                            itemObj.put("type", "ios_widget")
                            itemObj.put("widgetType", item.widgetType.name)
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
                                "ios_widget" -> {
                                    val typeName = obj.optString("widgetType")
                                    val widgetType = IOSWidgetType.entries.firstOrNull { it.name == typeName }
                                    if (widgetType != null) {
                                        items.add(
                                            HomeItem.BuiltInWidgetItem(id, widgetType, x, y, spanX, spanY)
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
            val pages = mutableListOf<HomePage>()
            val page0Items = mutableListOf<HomeItem>()

            // Top row on Page 0: iOS 17 Clock (2x2) + Calendar (2x2)
            var page0AppCapacity = (cols * rows).coerceAtLeast(1)
            if (cols >= 4 && rows >= 4) {
                page0Items.add(
                    HomeItem.BuiltInWidgetItem(
                        id = UUID.randomUUID().toString(),
                        widgetType = IOSWidgetType.CLOCK_2X2,
                        cellX = 0,
                        cellY = 0
                    )
                )
                page0Items.add(
                    HomeItem.BuiltInWidgetItem(
                        id = UUID.randomUUID().toString(),
                        widgetType = IOSWidgetType.CALENDAR_2X2,
                        cellX = 2,
                        cellY = 0
                    )
                )
                page0AppCapacity = cols * (rows - 2)
                val firstBatch = remaining.take(page0AppCapacity)
                firstBatch.forEachIndexed { idx, app ->
                    val x = idx % cols
                    val y = 2 + (idx / cols)
                    page0Items.add(
                        HomeItem.AppShortcut(UUID.randomUUID().toString(), app.componentKey, x, y)
                    )
                }
                pages.add(HomePage(0, page0Items))
                val rest = remaining.drop(page0AppCapacity)
                val fullCap = (cols * rows).coerceAtLeast(1)
                rest.chunked(fullCap).forEachIndexed { idx, chunk ->
                    val items = mutableListOf<HomeItem>()
                    chunk.forEachIndexed { ci, app ->
                        items.add(
                            HomeItem.AppShortcut(
                                UUID.randomUUID().toString(),
                                app.componentKey,
                                ci % cols,
                                ci / cols
                            )
                        )
                    }
                    pages.add(HomePage(idx + 1, items))
                }
            } else {
                if (remaining.isEmpty()) {
                    pages.add(HomePage(0))
                } else {
                    remaining.chunked(page0AppCapacity).forEachIndexed { pageIndex, chunk ->
                        val items = mutableListOf<HomeItem>()
                        chunk.forEachIndexed { idx, app ->
                            items.add(
                                HomeItem.AppShortcut(
                                    UUID.randomUUID().toString(),
                                    app.componentKey,
                                    idx % cols,
                                    idx / cols
                                )
                            )
                        }
                        pages.add(HomePage(pageIndex, items))
                    }
                }
            }

            return LauncherLayout(pages = pages, dockKeys = dockKeys)
        }
    }
}
