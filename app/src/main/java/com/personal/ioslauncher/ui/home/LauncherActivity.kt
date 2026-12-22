package com.personal.ioslauncher.ui.home

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.graphics.Color
import android.os.Bundle
import android.os.UserHandle
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.personal.ioslauncher.IOSLauncherApp
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.model.HomeItem
import com.personal.ioslauncher.data.model.HomePage
import com.personal.ioslauncher.data.model.LauncherLayout
import com.personal.ioslauncher.ui.applibrary.AppLibraryFragment
import com.personal.ioslauncher.ui.settings.EditAppDialog
import com.personal.ioslauncher.ui.settings.SettingsActivity
import com.personal.ioslauncher.ui.spotlight.SpotlightOverlayView
import com.personal.ioslauncher.ui.widget.LauncherAppWidgetHost
import com.personal.ioslauncher.ui.widget.WidgetPickerDialog
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

class LauncherActivity : AppCompatActivity() {

    private lateinit var app: IOSLauncherApp
    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: LauncherAppWidgetHost

    private lateinit var rootFrame: FrameLayout
    private lateinit var mainColumn: LinearLayout
    private lateinit var editToolbar: LinearLayout
    private lateinit var viewPager: ViewPager2
    private lateinit var indicatorRow: LinearLayout
    private lateinit var dockView: DockView
    private lateinit var spotlightView: SpotlightOverlayView

    private var layoutData: LauncherLayout = LauncherLayout(mutableListOf(HomePage(0)))
    private var editMode = false
    private var pendingIconEditKey: String? = null
    private var pendingWidgetInfo: Triple<Int, AppWidgetProviderInfo, Pair<Int, Int>>? = null
    private val widgetHostViews = mutableMapOf<Int, AppWidgetHostView>()

    private lateinit var gestureDetector: GestureDetector

    private val settingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        reloadAll()
    }

    private val pickIconLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val key = pendingIconEditKey
        pendingIconEditKey = null
        if (uri != null && key != null) {
            if (app.iconCacheManager.saveCustomIcon(key, uri)) {
                Toast.makeText(this, "Đã đổi icon", Toast.LENGTH_SHORT).show()
                refreshVisiblePages()
            } else {
                Toast.makeText(this, "Không đọc được ảnh đã chọn", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingWidgetInfo ?: return@registerForActivityResult
        val (widgetId, info, spans) = pending
        if (result.resultCode == RESULT_OK) {
            configureOrPlaceWidget(widgetId, info, spans.first, spans.second)
        } else {
            appWidgetHost.deleteAppWidgetId(widgetId)
            pendingWidgetInfo = null
        }
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingWidgetInfo ?: return@registerForActivityResult
        pendingWidgetInfo = null
        val (widgetId, info, spans) = pending
        if (result.resultCode == RESULT_OK) {
            insertWidgetIntoLayout(widgetId, info, spans.first, spans.second)
        } else {
            appWidgetHost.deleteAppWidgetId(widgetId)
        }
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshVisiblePages()
        }
    }

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            runOnUiThread { reloadAll() }
        }
        override fun onPackageAdded(packageName: String, user: UserHandle) {
            runOnUiThread { reloadAll() }
        }
        override fun onPackageChanged(packageName: String, user: UserHandle) {
            runOnUiThread { reloadAll() }
        }
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            runOnUiThread { reloadAll() }
        }
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            runOnUiThread { reloadAll() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as IOSLauncherApp
        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = LauncherAppWidgetHost(this, LauncherAppWidgetHost.HOST_ID)

        buildViews()
        setupGestures()
        setupBackPress()

        app.appRepository.registerPackageCallback(packageCallback)
        reloadAll()
    }

    override fun onStart() {
        super.onStart()
        try {
            appWidgetHost.startListening()
        } catch (_: Exception) {
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        registerReceiver(timeReceiver, filter)
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(timeReceiver)
        } catch (_: Exception) {
        }
        try {
            appWidgetHost.stopListening()
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        app.appRepository.unregisterPackageCallback(packageCallback)
        super.onDestroy()
    }

    private fun buildViews() {
        rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        mainColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Top edit-mode toolbar (hidden until edit mode)
        editToolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(4))
            visibility = View.GONE
        }
        val addWidgetBtn = TextView(this).apply {
            text = "+ Widget"
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_search_pill)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setOnClickListener { openWidgetPicker() }
        }
        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }
        val doneBtn = TextView(this).apply {
            text = getString(R.string.done)
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_search_pill)
            setPadding(dp(16), dp(6), dp(16), dp(6))
            setOnClickListener { setEditMode(false) }
        }
        editToolbar.addView(addWidgetBtn)
        editToolbar.addView(spacer)
        editToolbar.addView(doneBtn)
        mainColumn.addView(editToolbar)

        // ViewPager2: Home pages + AppLibrary page
        viewPager = ViewPager2(this).apply {
            id = View.generateViewId()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            offscreenPageLimit = 1
        }
        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateIndicators(position)
                val isAppLibrary = position >= layoutData.pages.size
                dockView.visibility = if (isAppLibrary) View.GONE else View.VISIBLE
                indicatorRow.visibility = if (isAppLibrary) View.GONE else View.VISIBLE
            }
        })
        mainColumn.addView(viewPager)

        // Indicator / Search pill row
        indicatorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(4), dp(16), dp(10))
        }
        mainColumn.addView(indicatorRow)

        // Fixed 4-icon Dock
        dockView = DockView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(12), 0, dp(12), dp(12))
            }
            listener = object : DockView.Listener {
                override fun onDockAppClick(app: AppInfo) {
                    launchApp(app)
                }
                override fun onDockAppLongClick(app: AppInfo, anchor: View) {
                    showDockAppMenu(app, anchor)
                }
                override fun onDockItemDropped(sourceType: String, sourceId: String, appKey: String) {
                    moveItemToDock(sourceType, sourceId, appKey)
                }
            }
        }
        mainColumn.addView(dockView)

        rootFrame.addView(mainColumn)

        // Spotlight Search overlay
        spotlightView = SpotlightOverlayView(this).apply {
            attach(app.appRepository, app.settingsStore, app.iconCacheManager)
            onLaunchApp = { launchApp(it) }
        }
        rootFrame.addView(spotlightView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))

        ViewCompat.setOnApplyWindowInsetsListener(rootFrame) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            mainColumn.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            spotlightView.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        setContentView(rootFrame)
    }

    private fun setupGestures() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || spotlightView.isShowing() || editMode) return false
                val onHomePage = viewPager.currentItem < layoutData.pages.size
                if (!onHomePage) return false
                val dy = e2.y - e1.y
                val dx = e2.x - e1.x
                if (dy > dp(70) && abs(dy) > abs(dx) * 1.4f && velocityY > 250f) {
                    spotlightView.show()
                    return true
                }
                return false
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!spotlightView.isShowing()) {
            gestureDetector.onTouchEvent(ev)
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun setupBackPress() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    spotlightView.isShowing() -> spotlightView.hide()
                    editMode -> setEditMode(false)
                    viewPager.currentItem != 0 -> viewPager.setCurrentItem(0, true)
                    // Do nothing on home screen page 0 (standard Android launcher behavior)
                }
            }
        })
    }

    private fun reloadAll() {
        lifecycleScope.launch {
            val settings = app.settingsStore.loadSettings()
            val visibleApps = app.appRepository.loadApps(includeHidden = false)
            val saved = app.layoutStorage.loadLayout()
            layoutData = if (saved == null) {
                LayoutStorageHelper.buildDefault(visibleApps, settings).also {
                    app.layoutStorage.saveLayout(it)
                }
            } else {
                reconcileLayout(saved, visibleApps, settings.gridColumns, settings.gridRows)
            }
            app.layoutStorage.saveLayout(layoutData)
            rebuildPagerAdapter()
            refreshDock()
            updateIndicators(viewPager.currentItem)
        }
    }

    private fun reconcileLayout(
        layout: LauncherLayout,
        visibleApps: List<AppInfo>,
        cols: Int,
        rows: Int
    ): LauncherLayout {
        val visibleKeys = visibleApps.map { it.componentKey }.toSet()
        val presentKeys = mutableSetOf<String>()

        layout.dockKeys.removeAll { it !in visibleKeys }
        presentKeys.addAll(layout.dockKeys)

        for (page in layout.pages) {
            val it = page.items.iterator()
            while (it.hasNext()) {
                when (val item = it.next()) {
                    is HomeItem.AppShortcut -> {
                        if (item.componentKey !in visibleKeys || item.componentKey in presentKeys) {
                            it.remove()
                        } else {
                            presentKeys.add(item.componentKey)
                        }
                    }
                    is HomeItem.FolderItem -> {
                        item.appKeys.removeAll { k -> k !in visibleKeys || k in presentKeys }
                        presentKeys.addAll(item.appKeys)
                        if (item.appKeys.isEmpty()) it.remove()
                    }
                    is HomeItem.WidgetItem -> Unit
                }
            }
        }

        // Add any newly installed / unhidden apps
        val missing = visibleApps.filter { it.componentKey !in presentKeys }
        for (appInfo in missing) {
            val (pageIdx, x, y) = findFirstEmptyCell(layout, cols, rows, 1, 1)
            ensurePage(layout, pageIdx)
            layout.pages[pageIdx].items.add(
                HomeItem.AppShortcut(UUID.randomUUID().toString(), appInfo.componentKey, x, y)
            )
        }

        // Remove empty trailing pages (keep at least 1)
        while (layout.pages.size > 1 && layout.pages.last().items.isEmpty()) {
            layout.pages.removeAt(layout.pages.lastIndex)
        }
        return layout
    }

    private fun rebuildPagerAdapter() {
        val pageCount = layoutData.pages.size
        val current = viewPager.currentItem.coerceIn(0, pageCount)
        viewPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = pageCount + 1 // + App Library
            override fun createFragment(position: Int): Fragment {
                return if (position < pageCount) {
                    HomePageFragment.newInstance(position)
                } else {
                    AppLibraryFragment()
                }
            }
        }
        viewPager.setCurrentItem(current, false)
    }

    private fun refreshVisiblePages() {
        for (f in supportFragmentManager.fragments) {
            when (f) {
                is HomePageFragment -> f.refreshContent()
                is AppLibraryFragment -> f.refreshContent()
            }
        }
        refreshDock()
    }

    private fun refreshDock() {
        val settings = app.settingsStore.loadSettings()
        dockView.bind(
            dockKeys = layoutData.dockKeys,
            appRepository = app.appRepository,
            iconCache = app.iconCacheManager,
            editMode = editMode,
            lowRamMode = settings.lowRamMode
        )
    }

    private fun updateIndicators(position: Int) {
        indicatorRow.removeAllViews()
        val searchPill = TextView(this).apply {
            text = "⌕  ${getString(R.string.search_hint)}"
            textSize = 12.5f
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_search_pill)
            setPadding(dp(14), dp(5), dp(14), dp(5))
            setOnClickListener { spotlightView.show() }
        }
        indicatorRow.addView(searchPill)

        if (layoutData.pages.size > 1) {
            val dots = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), 0, 0, 0)
            }
            for (i in 0 until layoutData.pages.size) {
                val dot = TextView(this).apply {
                    text = "●"
                    textSize = if (i == position) 9f else 7f
                    setTextColor(if (i == position) Color.WHITE else 0x66FFFFFF)
                    setPadding(dp(3), 0, dp(3), 0)
                }
                dots.addView(dot)
            }
            indicatorRow.addView(dots)
        }
    }

    fun bindHomePage(pageIndex: Int, gridView: HomeGridView) {
        val page = layoutData.pages.getOrNull(pageIndex) ?: return
        val settings = app.settingsStore.loadSettings()

        gridView.listener = object : HomeGridView.Listener {
            override fun onAppClick(app: AppInfo) {
                launchApp(app)
            }
            override fun onFolderClick(folder: HomeItem.FolderItem) {
                FolderOverlayDialog.show(
                    context = this@LauncherActivity,
                    folder = folder,
                    appRepository = app.appRepository,
                    iconCache = app.iconCacheManager,
                    onLaunchApp = { launchApp(it) },
                    onRename = { newTitle ->
                        folder.title = newTitle
                        saveAndRefresh()
                    },
                    onRemoveApp = { appKey ->
                        removeAppFromFolder(pageIndex, folder, appKey)
                    }
                )
            }
            override fun onItemLongClick(item: HomeItem, anchor: View) {
                showHomeItemMenu(pageIndex, item, anchor)
            }
            override fun onEmptyAreaLongClick() {
                showHomeBackgroundMenu()
            }
            override fun onDropOnEmptyCell(
                payload: HomeGridView.DragPayload,
                targetPage: Int,
                cellX: Int,
                cellY: Int
            ) {
                if (settings.lockLayout) return
                moveItemToCell(payload, targetPage, cellX, cellY)
            }
            override fun onDropOnItem(
                payload: HomeGridView.DragPayload,
                targetPage: Int,
                targetItem: HomeItem
            ) {
                if (settings.lockLayout) return
                handleDropOnItem(payload, targetPage, targetItem)
            }
            override fun onDragEdge(direction: Int) {
                val next = viewPager.currentItem + direction
                if (next in 0 until layoutData.pages.size) {
                    viewPager.setCurrentItem(next, true)
                } else if (direction > 0 && layoutData.pages.size < 8) {
                    layoutData.pages.add(HomePage(layoutData.pages.size))
                    rebuildPagerAdapter()
                    viewPager.setCurrentItem(layoutData.pages.lastIndex, true)
                }
            }
        }

        gridView.bind(
            pageIndex = pageIndex,
            items = page.items,
            settings = settings,
            editMode = editMode,
            appRepository = app.appRepository,
            iconCache = app.iconCacheManager,
            widgetViewProvider = { widgetItem -> getOrCreateWidgetView(widgetItem) }
        )
    }

    private fun getOrCreateWidgetView(widgetItem: HomeItem.WidgetItem): AppWidgetHostView? {
        widgetHostViews[widgetItem.appWidgetId]?.let { return it }
        val info = try {
            appWidgetManager.getAppWidgetInfo(widgetItem.appWidgetId)
        } catch (_: Exception) {
            null
        } ?: return null
        return try {
            appWidgetHost.createView(this, widgetItem.appWidgetId, info).also {
                it.setAppWidget(widgetItem.appWidgetId, info)
                widgetHostViews[widgetItem.appWidgetId] = it
            }
        } catch (_: Exception) {
            null
        }
    }

    fun launchApp(appInfo: AppInfo) {
        if (!app.appRepository.launchApp(appInfo)) {
            Toast.makeText(this, "Không thể mở ${appInfo.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun showAppQuickActions(appInfo: AppInfo, anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, "Sửa tên / đổi icon")
        popup.menu.add(0, 2, 1, "Ẩn ứng dụng")
        popup.menu.add(0, 3, 2, "Thông tin ứng dụng")
        popup.menu.add(0, 4, 3, "Gỡ cài đặt")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> openEditAppDialog(appInfo)
                2 -> {
                    app.settingsStore.setAppHidden(appInfo.componentKey, true)
                    reloadAll()
                }
                3 -> app.appRepository.openAppInfo(appInfo.packageName)
                4 -> app.appRepository.uninstallApp(appInfo.packageName)
            }
            true
        }
        popup.show()
    }

    private fun showHomeItemMenu(pageIndex: Int, item: HomeItem, anchor: View) {
        val locked = app.settingsStore.loadSettings().lockLayout
        val popup = PopupMenu(this, anchor)
        if (!locked) {
            popup.menu.add(0, 1, 0, if (editMode) "Xong sắp xếp" else "Sắp xếp màn hình")
        }
        when (item) {
            is HomeItem.AppShortcut -> {
                val info = app.appRepository.getApp(item.componentKey) ?: return
                popup.menu.add(0, 2, 1, "Sửa tên / đổi icon")
                if (!locked && layoutData.dockKeys.size < 4) {
                    popup.menu.add(0, 3, 2, "Chuyển vào Dock")
                }
                popup.menu.add(0, 4, 3, "Ẩn ứng dụng")
                popup.menu.add(0, 5, 4, "Thông tin ứng dụng")
                popup.menu.add(0, 6, 5, "Gỡ cài đặt")
                popup.menu.add(0, 7, 6, "Cài đặt Launcher")
                popup.setOnMenuItemClickListener { m ->
                    when (m.itemId) {
                        1 -> setEditMode(!editMode)
                        2 -> openEditAppDialog(info)
                        3 -> moveItemToDock("home", item.id, item.componentKey)
                        4 -> {
                            app.settingsStore.setAppHidden(info.componentKey, true)
                            reloadAll()
                        }
                        5 -> app.appRepository.openAppInfo(info.packageName)
                        6 -> app.appRepository.uninstallApp(info.packageName)
                        7 -> settingsLauncher.launch(Intent(this, SettingsActivity::class.java))
                    }
                    true
                }
            }
            is HomeItem.FolderItem -> {
                popup.menu.add(0, 2, 1, "Mở thư mục")
                if (!locked) {
                    popup.menu.add(0, 3, 2, "Giải tán thư mục")
                }
                popup.setOnMenuItemClickListener { m ->
                    when (m.itemId) {
                        1 -> setEditMode(!editMode)
                        2 -> FolderOverlayDialog.show(
                            this, item, app.appRepository, app.iconCacheManager,
                            { launchApp(it) },
                            { newTitle -> item.title = newTitle; saveAndRefresh() },
                            { key -> removeAppFromFolder(pageIndex, item, key) }
                        )
                        3 -> ungroupFolder(pageIndex, item)
                    }
                    true
                }
            }
            is HomeItem.WidgetItem -> {
                popup.menu.add(0, 2, 1, "Xóa Widget")
                popup.setOnMenuItemClickListener { m ->
                    when (m.itemId) {
                        1 -> setEditMode(!editMode)
                        2 -> removeWidget(pageIndex, item)
                    }
                    true
                }
            }
        }
        popup.show()
    }

    private fun showDockAppMenu(appInfo: AppInfo, anchor: View) {
        val locked = app.settingsStore.loadSettings().lockLayout
        val popup = PopupMenu(this, anchor)
        if (!locked) {
            popup.menu.add(0, 1, 0, if (editMode) "Xong sắp xếp" else "Sắp xếp màn hình")
            popup.menu.add(0, 2, 1, "Bỏ khỏi Dock")
        }
        popup.menu.add(0, 3, 2, "Sửa tên / đổi icon")
        popup.menu.add(0, 4, 3, "Ẩn ứng dụng")
        popup.menu.add(0, 5, 4, "Thông tin ứng dụng")
        popup.setOnMenuItemClickListener { m ->
            when (m.itemId) {
                1 -> setEditMode(!editMode)
                2 -> {
                    layoutData.dockKeys.remove(appInfo.componentKey)
                    val settings = app.settingsStore.loadSettings()
                    val (p, x, y) = findFirstEmptyCell(layoutData, settings.gridColumns, settings.gridRows, 1, 1)
                    ensurePage(layoutData, p)
                    layoutData.pages[p].items.add(
                        HomeItem.AppShortcut(UUID.randomUUID().toString(), appInfo.componentKey, x, y)
                    )
                    saveAndRefresh()
                }
                3 -> openEditAppDialog(appInfo)
                4 -> {
                    app.settingsStore.setAppHidden(appInfo.componentKey, true)
                    reloadAll()
                }
                5 -> app.appRepository.openAppInfo(appInfo.packageName)
            }
            true
        }
        popup.show()
    }

    private fun showHomeBackgroundMenu() {
        val popup = PopupMenu(this, mainColumn)
        if (!app.settingsStore.loadSettings().lockLayout) {
            popup.menu.add(0, 1, 0, if (editMode) "Xong sắp xếp" else "Sắp xếp màn hình")
            popup.menu.add(0, 2, 1, "Thêm Widget")
        }
        popup.menu.add(0, 3, 2, "Cài đặt Launcher")
        popup.setOnMenuItemClickListener { m ->
            when (m.itemId) {
                1 -> setEditMode(!editMode)
                2 -> openWidgetPicker()
                3 -> settingsLauncher.launch(Intent(this, SettingsActivity::class.java))
            }
            true
        }
        popup.show()
    }

    private fun openEditAppDialog(appInfo: AppInfo) {
        EditAppDialog.show(
            context = this,
            app = appInfo,
            hasCustomIcon = app.iconCacheManager.hasCustomIcon(appInfo.componentKey),
            onSaveLabel = { label ->
                app.settingsStore.setCustomLabel(appInfo.componentKey, label)
                reloadAll()
            },
            onPickIcon = {
                pendingIconEditKey = appInfo.componentKey
                pickIconLauncher.launch("image/*")
            },
            onResetIcon = {
                app.iconCacheManager.removeCustomIcon(appInfo.componentKey)
                refreshVisiblePages()
            }
        )
    }

    private fun setEditMode(enabled: Boolean) {
        editMode = enabled
        editToolbar.visibility = if (enabled) View.VISIBLE else View.GONE
        refreshVisiblePages()
    }

    private fun moveItemToDock(sourceType: String, sourceId: String, appKey: String) {
        if (layoutData.dockKeys.contains(appKey) || layoutData.dockKeys.size >= 4) return
        if (sourceType == "home") {
            for (page in layoutData.pages) {
                page.items.removeAll { it.id == sourceId }
            }
        }
        layoutData.dockKeys.add(appKey)
        saveAndRefresh()
    }

    private fun moveItemToCell(payload: HomeGridView.DragPayload, targetPage: Int, x: Int, y: Int) {
        val sourcePage = layoutData.pages.getOrNull(payload.sourcePage) ?: return
        val item = sourcePage.items.firstOrNull { it.id == payload.itemId } ?: return
        if (payload.sourcePage != targetPage) {
            sourcePage.items.remove(item)
            ensurePage(layoutData, targetPage)
            item.cellX = x
            item.cellY = y
            layoutData.pages[targetPage].items.add(item)
        } else {
            item.cellX = x
            item.cellY = y
        }
        saveAndRefresh()
    }

    private fun handleDropOnItem(
        payload: HomeGridView.DragPayload,
        targetPageIdx: Int,
        targetItem: HomeItem
    ) {
        val sourcePage = layoutData.pages.getOrNull(payload.sourcePage) ?: return
        val dragged = sourcePage.items.firstOrNull { it.id == payload.itemId } ?: return
        val targetPage = layoutData.pages.getOrNull(targetPageIdx) ?: return

        if (dragged is HomeItem.AppShortcut && targetItem is HomeItem.AppShortcut) {
            // Merge two apps into a new Folder!
            val folder = HomeItem.FolderItem(
                id = UUID.randomUUID().toString(),
                title = getString(R.string.folder_default_name),
                appKeys = mutableListOf(targetItem.componentKey, dragged.componentKey),
                cellX = targetItem.cellX,
                cellY = targetItem.cellY
            )
            sourcePage.items.remove(dragged)
            targetPage.items.remove(targetItem)
            targetPage.items.add(folder)
            saveAndRefresh()
        } else if (dragged is HomeItem.AppShortcut && targetItem is HomeItem.FolderItem) {
            if (!targetItem.appKeys.contains(dragged.componentKey)) {
                sourcePage.items.remove(dragged)
                targetItem.appKeys.add(dragged.componentKey)
                saveAndRefresh()
            }
        }
    }

    private fun removeAppFromFolder(pageIndex: Int, folder: HomeItem.FolderItem, appKey: String) {
        val settings = app.settingsStore.loadSettings()
        folder.appKeys.remove(appKey)
        val (p, x, y) = findFirstEmptyCell(layoutData, settings.gridColumns, settings.gridRows, 1, 1)
        ensurePage(layoutData, p)
        layoutData.pages[p].items.add(
            HomeItem.AppShortcut(UUID.randomUUID().toString(), appKey, x, y)
        )
        if (folder.appKeys.size == 1) {
            val last = folder.appKeys.first()
            layoutData.pages.getOrNull(pageIndex)?.items?.let { list ->
                list.remove(folder)
                list.add(HomeItem.AppShortcut(UUID.randomUUID().toString(), last, folder.cellX, folder.cellY))
            }
        } else if (folder.appKeys.isEmpty()) {
            layoutData.pages.getOrNull(pageIndex)?.items?.remove(folder)
        }
        saveAndRefresh()
    }

    private fun ungroupFolder(pageIndex: Int, folder: HomeItem.FolderItem) {
        val settings = app.settingsStore.loadSettings()
        val page = layoutData.pages.getOrNull(pageIndex) ?: return
        page.items.remove(folder)
        for (key in folder.appKeys) {
            val (p, x, y) = findFirstEmptyCell(layoutData, settings.gridColumns, settings.gridRows, 1, 1)
            ensurePage(layoutData, p)
            layoutData.pages[p].items.add(HomeItem.AppShortcut(UUID.randomUUID().toString(), key, x, y))
        }
        saveAndRefresh()
    }

    private fun openWidgetPicker() {
        val settings = app.settingsStore.loadSettings()
        WidgetPickerDialog.show(this, settings.gridColumns, settings.gridRows) { info, spanX, spanY ->
            val widgetId = appWidgetHost.allocateAppWidgetId()
            val allowed = appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider)
            if (allowed) {
                configureOrPlaceWidget(widgetId, info, spanX, spanY)
            } else {
                pendingWidgetInfo = Triple(widgetId, info, spanX to spanY)
                val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                }
                bindWidgetLauncher.launch(bindIntent)
            }
        }
    }

    private fun configureOrPlaceWidget(
        widgetId: Int,
        info: AppWidgetProviderInfo,
        spanX: Int,
        spanY: Int
    ) {
        if (info.configure != null) {
            pendingWidgetInfo = Triple(widgetId, info, spanX to spanY)
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = info.configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            configureWidgetLauncher.launch(intent)
        } else {
            insertWidgetIntoLayout(widgetId, info, spanX, spanY)
        }
    }

    private fun insertWidgetIntoLayout(
        widgetId: Int,
        info: AppWidgetProviderInfo,
        spanX: Int,
        spanY: Int
    ) {
        val settings = app.settingsStore.loadSettings()
        val (pageIdx, x, y) = findFirstEmptyCell(layoutData, settings.gridColumns, settings.gridRows, spanX, spanY)
        ensurePage(layoutData, pageIdx)
        layoutData.pages[pageIdx].items.add(
            HomeItem.WidgetItem(
                id = UUID.randomUUID().toString(),
                appWidgetId = widgetId,
                providerComponent = info.provider.flattenToString(),
                cellX = x,
                cellY = y,
                spanX = spanX,
                spanY = spanY
            )
        )
        saveAndRefresh()
        viewPager.setCurrentItem(pageIdx, true)
    }

    private fun removeWidget(pageIndex: Int, item: HomeItem.WidgetItem) {
        layoutData.pages.getOrNull(pageIndex)?.items?.remove(item)
        widgetHostViews.remove(item.appWidgetId)
        try {
            appWidgetHost.deleteAppWidgetId(item.appWidgetId)
        } catch (_: Exception) {
        }
        saveAndRefresh()
    }

    private fun saveAndRefresh() {
        app.layoutStorage.saveLayout(layoutData)
        rebuildPagerAdapter()
        refreshVisiblePages()
        updateIndicators(viewPager.currentItem)
    }

    private fun ensurePage(layout: LauncherLayout, index: Int) {
        while (layout.pages.size <= index) {
            layout.pages.add(HomePage(layout.pages.size))
        }
    }

    private fun findFirstEmptyCell(
        layout: LauncherLayout,
        cols: Int,
        rows: Int,
        spanX: Int,
        spanY: Int
    ): Triple<Int, Int, Int> {
        for (p in layout.pages.indices) {
            val occupied = Array(rows) { BooleanArray(cols) }
            for (item in layout.pages[p].items) {
                for (yy in item.cellY until (item.cellY + item.spanY).coerceAtMost(rows)) {
                    for (xx in item.cellX until (item.cellX + item.spanX).coerceAtMost(cols)) {
                        if (yy >= 0 && xx >= 0) occupied[yy][xx] = true
                    }
                }
            }
            for (y in 0..(rows - spanY).coerceAtLeast(0)) {
                for (x in 0..(cols - spanX).coerceAtLeast(0)) {
                    var free = true
                    outer@ for (dy in 0 until spanY) {
                        for (dx in 0 until spanX) {
                            if (y + dy >= rows || x + dx >= cols || occupied[y + dy][x + dx]) {
                                free = false
                                break@outer
                            }
                        }
                    }
                    if (free) return Triple(p, x, y)
                }
            }
        }
        return Triple(layout.pages.size, 0, 0)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}

private object LayoutStorageHelper {
    fun buildDefault(
        apps: List<AppInfo>,
        settings: com.personal.ioslauncher.data.model.LauncherSettings
    ): LauncherLayout {
        return com.personal.ioslauncher.data.repo.LayoutStorage.buildDefaultLayout(
            apps, settings.gridColumns, settings.gridRows
        )
    }
}
