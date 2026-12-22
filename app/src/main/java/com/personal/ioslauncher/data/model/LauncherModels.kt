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
    val showClockSecondHand: Boolean = false
)

data class IconPackInfo(
    val packageName: String,
    val label: String
)
