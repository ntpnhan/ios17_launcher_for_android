package com.personal.ioslauncher

import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.model.HomeItem
import com.personal.ioslauncher.data.model.HomePage
import com.personal.ioslauncher.data.model.IOSWidgetType
import com.personal.ioslauncher.data.model.LauncherLayout
import com.personal.ioslauncher.data.repo.LayoutStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutStorageTest {

    @Test
    fun jsonRoundTripPreservesShortcutsFoldersWidgetsAndDock() {
        val original = LauncherLayout(
            pages = mutableListOf(
                HomePage(
                    index = 0,
                    items = mutableListOf(
                        HomeItem.AppShortcut("a1", "com.example.a/Main", 0, 0),
                        HomeItem.FolderItem(
                            "f1",
                            "Mạng xã hội",
                            mutableListOf("com.fb/Main", "com.zalo/Main"),
                            1,
                            0
                        ),
                        HomeItem.WidgetItem("w1", 42, "com.clock/Widget", 0, 2, 4, 2),
                        HomeItem.BuiltInWidgetItem("bw1", IOSWidgetType.CLOCK_2X2, 0, 4, 2, 2)
                    )
                )
            ),
            dockKeys = mutableListOf("com.phone/Main", "com.sms/Main")
        )

        val json = LayoutStorage.toJson(original)
        val restored = LayoutStorage.fromJson(json)

        assertEquals(listOf("com.phone/Main", "com.sms/Main"), restored.dockKeys)
        assertEquals(1, restored.pages.size)
        val items = restored.pages[0].items
        assertEquals(4, items.size)

        val app = items[0] as HomeItem.AppShortcut
        assertEquals("com.example.a/Main", app.componentKey)

        val folder = items[1] as HomeItem.FolderItem
        assertEquals("Mạng xã hội", folder.title)
        assertEquals(2, folder.appKeys.size)

        val widget = items[2] as HomeItem.WidgetItem
        assertEquals(42, widget.appWidgetId)
        assertEquals(4, widget.spanX)
        assertEquals(2, widget.spanY)

        val builtIn = items[3] as HomeItem.BuiltInWidgetItem
        assertEquals(IOSWidgetType.CLOCK_2X2, builtIn.widgetType)
        assertEquals(2, builtIn.spanX)
        assertEquals(2, builtIn.spanY)
    }

    @Test
    fun buildDefaultLayoutIncludesIosWidgetsAndDock() {
        val apps = listOf(
            AppInfo("com.android.dialer", "Main", "Điện thoại"),
            AppInfo("com.android.mms", "Main", "Tin nhắn"),
            AppInfo("com.android.chrome", "Main", "Chrome"),
            AppInfo("com.android.camera", "Main", "Camera"),
            AppInfo("com.zing.zalo", "Main", "Zalo"),
            AppInfo("com.facebook.katana", "Main", "Facebook")
        )
        val layout = LayoutStorage.buildDefaultLayout(apps, cols = 4, rows = 6)
        assertEquals(4, layout.dockKeys.size)
        assertTrue(layout.pages.isNotEmpty())
        val items = layout.pages[0].items
        // 2 built-in widgets (CLOCK_2X2 + CALENDAR_2X2) + 2 remaining apps
        assertEquals(4, items.size)
        assertTrue(items[0] is HomeItem.BuiltInWidgetItem)
        assertTrue(items[1] is HomeItem.BuiltInWidgetItem)
    }
}
