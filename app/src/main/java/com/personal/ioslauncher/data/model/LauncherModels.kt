package com.personal.ioslauncher.data.model

enum class AppCategory(val displayName: String, val sortOrder: Int) {
    SOCIAL("Mạng xã hội", 0),
    UTILITIES("Tiện ích", 1),
    ENTERTAINMENT("Giải trí", 2),
    PRODUCTIVITY("Công việc", 3),
    TOOLS("Công cụ", 4),
    SHOPPING("Mua sắm", 5),
    FINANCE("Tài chính", 6),
    GAMES("Trò chơi", 7),
    SYSTEM("Hệ thống", 8),
    OTHER("Khác", 9)
}

enum class IOSWidgetType(
    val displayName: String,
    val description: String,
    val defaultSpanX: Int,
    val defaultSpanY: Int
) {
    CLOCK_2X2("Đồng hồ iOS", "Giờ & ngày Việt Nam", 2, 2),
    CALENDAR_2X2("Lịch iOS", "Thứ, ngày & tháng hiện tại", 2, 2),
    BATTERY_2X2("Pin & RAM", "Mức pin, sạc & RAM máy", 2, 2),
    NOTES_4X2("Ghi chú nhanh", "Chạm để sửa ghi chú", 4, 2)
}

data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val componentKey: String = "$packageName/$activityName",
    val category: AppCategory = AppCategory.OTHER
)

sealed class HomeItem {
    abstract val id: String
    abstract var cellX: Int
    abstract var cellY: Int
    open var spanX: Int = 1
    open var spanY: Int = 1

    data class AppShortcut(
        override val id: String,
        val componentKey: String,
        override var cellX: Int,
        override var cellY: Int,
        override var spanX: Int = 1,
        override var spanY: Int = 1
    ) : HomeItem()

    data class FolderItem(
        override val id: String,
        var title: String,
        val appKeys: MutableList<String>,
        override var cellX: Int,
        override var cellY: Int,
        override var spanX: Int = 1,
        override var spanY: Int = 1
    ) : HomeItem()

    data class WidgetItem(
        override val id: String,
        val appWidgetId: Int,
        val providerComponent: String,
        override var cellX: Int,
        override var cellY: Int,
        override var spanX: Int,
        override var spanY: Int
    ) : HomeItem()

    data class BuiltInWidgetItem(
        override val id: String,
        val widgetType: IOSWidgetType,
        override var cellX: Int,
        override var cellY: Int,
        override var spanX: Int = widgetType.defaultSpanX,
        override var spanY: Int = widgetType.defaultSpanY
    ) : HomeItem()
}

data class HomePage(
    val index: Int,
    val items: MutableList<HomeItem> = mutableListOf()
)

data class LauncherLayout(
    val pages: MutableList<HomePage> = mutableListOf(),
    val dockKeys: MutableList<String> = mutableListOf()
)

data class LauncherSettings(
    val gridColumns: Int = 4,
    val gridRows: Int = 6,
    val showLabels: Boolean = true,
    val useBuiltInIcons: Boolean = true,
    val squircleMask: Boolean = true,
    val iconPackPackage: String = "",
    val lockLayout: Boolean = false,
    val lowRamMode: Boolean = false,
    val showClockSecondHand: Boolean = false,
    val darkGlassTheme: Boolean = false,
    val enableTodayView: Boolean = true,
    val showNotificationBadges: Boolean = true,
    val enableTopEdgeOverlay: Boolean = false
)

data class IconPackInfo(
    val packageName: String,
    val label: String
)
