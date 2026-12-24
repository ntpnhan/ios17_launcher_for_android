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
import com.personal.ioslauncher.data.model.IOSWidgetType
import com.personal.ioslauncher.data.model.LauncherLayout
import com.personal.ioslauncher.service.LauncherNotificationService
import com.personal.ioslauncher.service.TopEdgeGestureService
import com.personal.ioslauncher.ui.applibrary.AppLibraryFragment
import com.personal.ioslauncher.ui.controlcenter.ControlCenterOverlayView
import com.personal.ioslauncher.ui.notifications.NotificationCenterOverlayView
import com.personal.ioslauncher.ui.settings.EditAppDialog
import com.personal.ioslauncher.ui.settings.SettingsActivity
import com.personal.ioslauncher.ui.spotlight.SpotlightOverlayView
import com.personal.ioslauncher.ui.today.TodayViewFragment
import com.personal.ioslauncher.ui.widget.IOSBuiltInWidgetView
import com.personal.ioslauncher.ui.widget.LauncherAppWidgetHost
import com.personal.ioslauncher.ui.widget.WidgetPickerDialog
import com.personal.ioslauncher.util.PullDownTarget
import com.personal.ioslauncher.util.TopPullDownHelper
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

class LauncherActivity : AppCompatActivity() {

    private lateinit var app: IOSLauncherApp
    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: LauncherAppWidgetHost
    private var launcherApps: LauncherApps? = null

    private lateinit var rootFrame: FrameLayout
    private lateinit var mainColumn: LinearLayout
    private lateinit var editToolbar: LinearLayout
    private lateinit var viewPager: ViewPager2
    private lateinit var indicatorRow: LinearLayout
    private lateinit var dockView: DockView
    private lateinit var spotlightView: SpotlightOverlayView
    private lateinit var controlCenterView: ControlCenterOverlayView
    private lateinit var notificationCenterView: NotificationCenterOverlayView

    private var activePullTarget: PullDownTarget? = null
    private var pullDownStartX = 0f
    private var pullDownStartY = 0f
    private var pullDownDragging = false

    private var layoutData: LauncherLayout = LauncherLayout(mutableListOf(HomePage(0)))
    private var editMode = false
    private var hasInitializedStartPage = false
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

    private fun todayOffset(): Int = if (app.settingsStore.loadSettings().enableTodayView) 1 else 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as IOSLauncherApp
        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = LauncherAppWidgetHost(this, LauncherAppWidgetHost.HOST_ID)
        launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

        buildViews()
        setupGestures()
        setupBackPress()

        app.appRepository.registerPackageCallback(packageCallback)
        LauncherNotificationService.onBadgesChanged = {
            runOnUiThread { refreshVisiblePages() }
        }
        LauncherNotificationService.onNotificationsChanged = {
            runOnUiThread {
                if (notificationCenterView.isShowing()) {
                    notificationCenterView.refreshContent()
                }
                if (controlCenterView.isShowing()) {
                    controlCenterView.refreshState()
                }
            }
        }
        TopEdgeGestureService.sync(this, app.settingsStore.loadSettings().enableTopEdgeOverlay)
        reloadAll()
    }

    override fun onResume() {
        super.onResume()
        TopEdgeGestureService.sync(this, app.settingsStore.loadSettings().enableTopEdgeOverlay)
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
        LauncherNotificationService.onBadgesChanged = null
        LauncherNotificationService.onNotificationsChanged = null
        app.appRepository.unregisterPackageCallback(packageCallback)
        super.onDestroy()
    }

    fun openSpotlight() {
        if (!controlCenterView.isShowing() && !notificationCenterView.isShowing()) {
            spotlightView.show()
        }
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

        // ViewPager2: [TodayView?] + Home pages + AppLibrary page
        viewPager = ViewPager2(this).apply {
            id = View.generateViewId()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            offscreenPageLimit = 1
        }
        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val offset = todayOffset()
                val isToday = offset == 1 && position == 0
                val isAppLibrary = position >= offset + layoutData.pages.size
                dockView.visibility = if (isToday || isAppLibrary) View.GONE else View.VISIBLE
                indicatorRow.visibility = if (isToday || isAppLibrary) View.GONE else View.VISIBLE
                updateIndicators(position)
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

        // iOS 17 Notification Center (Cover Sheet) overlay
        notificationCenterView = NotificationCenterOverlayView(this)
        rootFrame.addView(notificationCenterView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))

        // iOS 17 Control Center overlay
        controlCenterView = ControlCenterOverlayView(this).apply {
            onOpenSettings = {
                settingsLauncher.launch(Intent(this@LauncherActivity, SettingsActivity::class.java))
            }
        }
        rootFrame.addView(controlCenterView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))

        ViewCompat.setOnApplyWindowInsetsListener(rootFrame) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            mainColumn.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            spotlightView.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            notificationCenterView.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            controlCenterView.setPadding(bars.left, bars.top, bars.right, bars.bottom)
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
                if (e1 == null || pullDownDragging || spotlightView.isShowing() ||
                    controlCenterView.isShowing() || notificationCenterView.isShowing() || editMode
                ) {
                    return false
                }
                val offset = todayOffset()
                val pos = viewPager.currentItem
                val onHomePage = pos in offset until (offset + layoutData.pages.size)
                if (!onHomePage) return false

                val dy = e2.y - e1.y
                val dx = e2.x - e1.x
                if (dy > dp(70) && abs(dy) > abs(dx) * 1.4f && velocityY > 250f) {
                    val target = TopPullDownHelper.classifyPullDown(
                        e1.x, e1.y,
                        resources.displayMetrics.widthPixels,
                        resources.displayMetrics.heightPixels
                    )
                    when (target) {
                        PullDownTarget.CONTROL_CENTER -> controlCenterView.show()
                        PullDownTarget.NOTIFICATION_CENTER -> notificationCenterView.show()
                        PullDownTarget.SPOTLIGHT -> spotlightView.show()
                    }
                    return true
                }
                return false
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val anyOverlay = spotlightView.isShowing() ||
            controlCenterView.isShowing() ||
            notificationCenterView.isShowing()

        if (!anyOverlay && !editMode) {
            val offset = todayOffset()
            val pos = viewPager.currentItem
            val onHomePage = pos in offset until (offset + layoutData.pages.size)
            val screenW = resources.displayMetrics.widthPixels
            val screenH = resources.displayMetrics.heightPixels

            if (onHomePage) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        pullDownStartX = ev.rawX
                        pullDownStartY = ev.rawY
                        pullDownDragging = false
                        val candidate = TopPullDownHelper.classifyPullDown(ev.rawX, ev.rawY, screenW, screenH)
                        activePullTarget = if (candidate == PullDownTarget.SPOTLIGHT) null else candidate
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val target = activePullTarget
                        if (target != null) {
                            val dy = ev.rawY - pullDownStartY
                            val dx = ev.rawX - pullDownStartX
                            if (!pullDownDragging && dy > dp(18) && dy > abs(dx) * 1.3f) {
                                pullDownDragging = true
                                when (target) {
                                    PullDownTarget.NOTIFICATION_CENTER -> notificationCenterView.beginInteractivePull()
                                    PullDownTarget.CONTROL_CENTER -> controlCenterView.beginInteractivePull()
                                    PullDownTarget.SPOTLIGHT -> Unit
                                }
                            }
                            if (pullDownDragging) {
                                val fraction = (dy / (screenH * 0.28f)).coerceIn(0f, 1f)
                                when (target) {
                                    PullDownTarget.NOTIFICATION_CENTER -> notificationCenterView.updateInteractivePull(fraction)
                                    PullDownTarget.CONTROL_CENTER -> controlCenterView.updateInteractivePull(fraction)
                                    PullDownTarget.SPOTLIGHT -> Unit
                                }
                                return true
                            }
                        }
                    }
                }
            }
        }

        if (pullDownDragging && (ev.actionMasked == MotionEvent.ACTION_MOVE ||
                ev.actionMasked == MotionEvent.ACTION_UP ||
                ev.actionMasked == MotionEvent.ACTION_CANCEL)
        ) {
            val screenH = resources.displayMetrics.heightPixels
            val dy = ev.rawY - pullDownStartY
            val target = activePullTarget
            if (ev.actionMasked == MotionEvent.ACTION_MOVE) {
                val fraction = (dy / (screenH * 0.28f)).coerceIn(0f, 1f)
                when (target) {
                    PullDownTarget.NOTIFICATION_CENTER -> notificationCenterView.updateInteractivePull(fraction)
                    PullDownTarget.CONTROL_CENTER -> controlCenterView.updateInteractivePull(fraction)
                    else -> Unit
                }
                return true
            } else {
                val open = ev.actionMasked == MotionEvent.ACTION_UP && dy > screenH * 0.14f
                when (target) {
                    PullDownTarget.NOTIFICATION_CENTER -> notificationCenterView.settleInteractivePull(open)
                    PullDownTarget.CONTROL_CENTER -> controlCenterView.settleInteractivePull(open)
                    else -> Unit
                }
                pullDownDragging = false
                activePullTarget = null
                return true
            }
        } else if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            activePullTarget = null
        }

        if (!anyOverlay) {
            gestureDetector.onTouchEvent(ev)
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun setupBackPress() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val homePos = todayOffset()
                when {
                    notificationCenterView.isShowing() -> notificationCenterView.hide()
                    controlCenterView.isShowing() -> controlCenterView.hide()
                    spotlightView.isShowing() -> spotlightView.hide()
                    editMode -> setEditMode(false)
                    viewPager.currentItem != homePos -> viewPager.setCurrentItem(homePos, true)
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
                com.personal.ioslauncher.data.repo.LayoutStorage.buildDefaultLayout(
                    visibleApps, settings.gridColumns, settings.gridRows
                ).also {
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
                    is HomeItem.WidgetItem, is HomeItem.BuiltInWidgetItem -> Unit
                }
            }
        }

        val missing = visibleApps.filter { it.componentKey !in presentKeys }
        for (appInfo in missing) {
            val (pageIdx, x, y) = findFirstEmptyCell(layout, cols, rows, 1, 1)
            ensurePage(layout, pageIdx)
            layout.pages[pageIdx].items.add(
                HomeItem.AppShortcut(UUID.randomUUID().toString(), appInfo.componentKey, x, y)
            )
        }

        while (layout.pages.size > 1 && layout.pages.last().items.isEmpty()) {
            layout.pages.removeAt(layout.pages.lastIndex)
        }
        return layout
    }

    private fun rebuildPagerAdapter() {
        val offset = todayOffset()
        val homeCount = layoutData.pages.size
        val totalCount = offset + homeCount + 1 // [Today?] + Home + App Library
        val target = if (!hasInitializedStartPage) {
            hasInitializedStartPage = true
            offset // open directly on first Home page, just like iOS 17
        } else {
            viewPager.currentItem.coerceIn(0, totalCount - 1)
        }

        viewPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = totalCount
            override fun createFragment(position: Int): Fragment {
                return when {
                    offset == 1 && position == 0 -> TodayViewFragment()
                    position < offset + homeCount -> HomePageFragment.newInstance(position - offset)
                    else -> AppLibraryFragment()
                }
            }
        }
        viewPager.setCurrentItem(target, false)
        val isToday = offset == 1 && target == 0
        val isAppLibrary = target >= offset + homeCount
        dockView.visibility = if (isToday || isAppLibrary) View.GONE else View.VISIBLE
        indicatorRow.visibility = if (isToday || isAppLibrary) View.GONE else View.VISIBLE
    }

    private fun refreshVisiblePages() {
        for (f in supportFragmentManager.fragments) {
            when (f) {
                is HomePageFragment -> f.refreshContent()
                is AppLibraryFragment -> f.refreshContent()
                is TodayViewFragment -> f.refreshContent()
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
            lowRamMode = settings.lowRamMode,
            darkGlass = settings.darkGlassTheme,
            showBadges = settings.showNotificationBadges
        )
    }

    private fun updateIndicators(position: Int) {
        val settings = app.settingsStore.loadSettings()
        val offset = todayOffset()
        val homePos = position - offset

        indicatorRow.removeAllViews()
        val searchPill = TextView(this).apply {
            text = "⌕  ${getString(R.string.search_hint)}"
            textSize = 12.5f
            setTextColor(Color.WHITE)
            setBackgroundResource(
                if (settings.darkGlassTheme) R.drawable.bg_search_pill_dark else R.drawable.bg_search_pill
            )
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
                    textSize = if (i == homePos) 9f else 7f
                    setTextColor(if (i == homePos) Color.WHITE else 0x66FFFFFF)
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
                val offset = todayOffset()
                val currentHome = viewPager.currentItem - offset
                val nextHome = currentHome + direction
                if (nextHome in 0 until layoutData.pages.size) {
                    viewPager.setCurrentItem(offset + nextHome, true)
                } else if (direction > 0 && layoutData.pages.size < 8) {
                    layoutData.pages.add(HomePage(layoutData.pages.size))
                    rebuildPagerAdapter()
                    viewPager.setCurrentItem(offset + layoutData.pages.lastIndex, true)
                }
            }
            override fun onBuiltInWidgetUpdated() {
                refreshVisiblePages()
            }
            override fun onBuiltInWidgetTap(type: IOSWidgetType) {
                when (type) {
                    IOSWidgetType.CLOCK_2X2 -> try {
                        startActivity(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                    }
                    IOSWidgetType.CALENDAR_2X2 -> try {
                        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                    }
                    IOSWidgetType.BATTERY_2X2 -> try {
                        startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                    }
                    IOSWidgetType.NOTES_4X2 -> Unit
                }
            }
        }

        gridView.bind(
            pageIndex = pageIndex,
            items = page.items,
            settings = settings,
            settingsStore = app.settingsStore,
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
        val icon = app.iconCacheManager.getIcon(appInfo, app.appRepository, dp(48))
        val shortcuts = IOSContextMenuDialog.queryAppShortcuts(this, appInfo.packageName)
        IOSContextMenuDialog.show(
            context = this,
            anchor = anchor,
            title = appInfo.label,
            iconBitmap = icon,
            shortcuts = shortcuts,
            launcherApps = launcherApps,
            actions = listOf(
                IOSContextMenuDialog.Action("Sửa tên / đổi icon") { openEditAppDialog(appInfo) },
                IOSContextMenuDialog.Action("Ẩn ứng dụng") {
                    app.settingsStore.setAppHidden(appInfo.componentKey, true)
                    reloadAll()
                },
                IOSContextMenuDialog.Action("Thông tin ứng dụng") {
                    app.appRepository.openAppInfo(appInfo.packageName)
                },
                IOSContextMenuDialog.Action("Gỡ cài đặt", destructive = true) {
                    app.appRepository.uninstallApp(appInfo.packageName)
                }
            )
        )
    }

    private fun showHomeItemMenu(pageIndex: Int, item: HomeItem, anchor: View) {
        val locked = app.settingsStore.loadSettings().lockLayout
        val actions = mutableListOf<IOSContextMenuDialog.Action>()
        if (!locked) {
            actions.add(IOSContextMenuDialog.Action(if (editMode) "Xong sắp xếp" else "Sắp xếp màn hình") {
                setEditMode(!editMode)
            })
        }

        when (item) {
            is HomeItem.AppShortcut -> {
                val info = app.appRepository.getApp(item.componentKey) ?: return
                val icon = app.iconCacheManager.getIcon(info, app.appRepository, dp(48))
                val shortcuts = IOSContextMenuDialog.queryAppShortcuts(this, info.packageName)
                actions.add(IOSContextMenuDialog.Action("Sửa tên / đổi icon") { openEditAppDialog(info) })
                if (!locked && layoutData.dockKeys.size < 4) {
                    actions.add(IOSContextMenuDialog.Action("Chuyển vào Dock") {
                        moveItemToDock("home", item.id, item.componentKey)
                    })
                }
                actions.add(IOSContextMenuDialog.Action("Ẩn ứng dụng") {
                    app.settingsStore.setAppHidden(info.componentKey, true)
                    reloadAll()
                })
                actions.add(IOSContextMenuDialog.Action("Thông tin ứng dụng") {
                    app.appRepository.openAppInfo(info.packageName)
                })
                actions.add(IOSContextMenuDialog.Action("Cài đặt Launcher") {
                    settingsLauncher.launch(Intent(this, SettingsActivity::class.java))
                })
                actions.add(IOSContextMenuDialog.Action("Gỡ cài đặt", destructive = true) {
                    app.appRepository.uninstallApp(info.packageName)
                })
                IOSContextMenuDialog.show(this, anchor, info.label, icon, shortcuts, launcherApps, actions)
            }
            is HomeItem.FolderItem -> {
                actions.add(IOSContextMenuDialog.Action("Mở thư mục") {
                    FolderOverlayDialog.show(
                        this, item, app.appRepository, app.iconCacheManager,
                        { launchApp(it) },
                        { newTitle -> item.title = newTitle; saveAndRefresh() },
                        { key -> removeAppFromFolder(pageIndex, item, key) }
                    )
                })
                if (!locked) {
                    actions.add(IOSContextMenuDialog.Action("Giải tán thư mục", destructive = true) {
                        ungroupFolder(pageIndex, item)
                    })
                }
                IOSContextMenuDialog.show(this, anchor, item.title, actions = actions)
            }
            is HomeItem.WidgetItem -> {
                actions.add(IOSContextMenuDialog.Action("Xóa Widget", destructive = true) {
                    removeWidget(pageIndex, item)
                })
                IOSContextMenuDialog.show(this, anchor, "Widget Android", actions = actions)
            }
            is HomeItem.BuiltInWidgetItem -> {
                if (item.widgetType == IOSWidgetType.NOTES_4X2) {
                    actions.add(IOSContextMenuDialog.Action("Sửa ghi chú") {
                        IOSBuiltInWidgetView.showEditNoteDialog(this, app.settingsStore) {
                            refreshVisiblePages()
                        }
                    })
                }
                actions.add(IOSContextMenuDialog.Action("Xóa Widget", destructive = true) {
                    layoutData.pages.getOrNull(pageIndex)?.items?.remove(item)
                    saveAndRefresh()
                })
                IOSContextMenuDialog.show(this, anchor, item.widgetType.displayName, actions = actions)
            }
        }
    }

    private fun showDockAppMenu(appInfo: AppInfo, anchor: View) {
        val locked = app.settingsStore.loadSettings().lockLayout
        val icon = app.iconCacheManager.getIcon(appInfo, app.appRepository, dp(48))
        val shortcuts = IOSContextMenuDialog.queryAppShortcuts(this, appInfo.packageName)
        val actions = mutableListOf<IOSContextMenuDialog.Action>()
        if (!locked) {
            actions.add(IOSContextMenuDialog.Action(if (editMode) "Xong sắp xếp" else "Sắp xếp màn hình") {
                setEditMode(!editMode)
            })
            actions.add(IOSContextMenuDialog.Action("Bỏ khỏi Dock") {
                layoutData.dockKeys.remove(appInfo.componentKey)
                val settings = app.settingsStore.loadSettings()
                val (p, x, y) = findFirstEmptyCell(layoutData, settings.gridColumns, settings.gridRows, 1, 1)
                ensurePage(layoutData, p)
                layoutData.pages[p].items.add(
                    HomeItem.AppShortcut(UUID.randomUUID().toString(), appInfo.componentKey, x, y)
                )
                saveAndRefresh()
            })
        }
        actions.add(IOSContextMenuDialog.Action("Sửa tên / đổi icon") { openEditAppDialog(appInfo) })
        actions.add(IOSContextMenuDialog.Action("Ẩn ứng dụng") {
            app.settingsStore.setAppHidden(appInfo.componentKey, true)
            reloadAll()
        })
        actions.add(IOSContextMenuDialog.Action("Thông tin ứng dụng") {
            app.appRepository.openAppInfo(appInfo.packageName)
        })
        IOSContextMenuDialog.show(this, anchor, appInfo.label, icon, shortcuts, launcherApps, actions)
    }

    private fun showHomeBackgroundMenu() {
        val locked = app.settingsStore.loadSettings().lockLayout
        val actions = mutableListOf<IOSContextMenuDialog.Action>()
        if (!locked) {
            actions.add(IOSContextMenuDialog.Action(if (editMode) "Xong sắp xếp" else "Sắp xếp màn hình") {
                setEditMode(!editMode)
            })
            actions.add(IOSContextMenuDialog.Action("Thêm Widget") { openWidgetPicker() })
        }
        actions.add(IOSContextMenuDialog.Action("Trung tâm thông báo") { notificationCenterView.show() })
        actions.add(IOSContextMenuDialog.Action("Trung tâm điều khiển") { controlCenterView.show() })
        actions.add(IOSContextMenuDialog.Action("Đổi hình nền") {
            try {
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Chọn hình nền"))
            } catch (_: Exception) {
            }
        })
        actions.add(IOSContextMenuDialog.Action("Cài đặt Launcher") {
            settingsLauncher.launch(Intent(this, SettingsActivity::class.java))
        })
        IOSContextMenuDialog.show(this, mainColumn, "Màn hình chính", actions = actions)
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
        WidgetPickerDialog.show(
            context = this,
            gridCols = settings.gridColumns,
            gridRows = settings.gridRows,
            onBuiltInSelected = { type -> insertBuiltInWidget(type) },
            onSelected = { info, spanX, spanY ->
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
        )
    }

    private fun insertBuiltInWidget(type: IOSWidgetType) {
        val settings = app.settingsStore.loadSettings()
        val spanX = type.defaultSpanX.coerceAtMost(settings.gridColumns)
        val spanY = type.defaultSpanY.coerceAtMost(settings.gridRows)
        val (pageIdx, x, y) = findFirstEmptyCell(layoutData, settings.gridColumns, settings.gridRows, spanX, spanY)
        ensurePage(layoutData, pageIdx)
        layoutData.pages[pageIdx].items.add(
            HomeItem.BuiltInWidgetItem(UUID.randomUUID().toString(), type, x, y, spanX, spanY)
        )
        saveAndRefresh()
        viewPager.setCurrentItem(todayOffset() + pageIdx, true)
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
        viewPager.setCurrentItem(todayOffset() + pageIdx, true)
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
