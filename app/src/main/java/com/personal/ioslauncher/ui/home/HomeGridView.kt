package com.personal.ioslauncher.ui.home

import android.appwidget.AppWidgetHostView
import android.content.ClipData
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.text.TextUtils
import android.util.AttributeSet
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.RotateAnimation
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.model.HomeItem
import com.personal.ioslauncher.data.model.IOSWidgetType
import com.personal.ioslauncher.data.model.LauncherSettings
import com.personal.ioslauncher.data.repo.AppRepository
import com.personal.ioslauncher.data.repo.SettingsStore
import com.personal.ioslauncher.icons.IconCacheManager
import com.personal.ioslauncher.service.LauncherNotificationService
import com.personal.ioslauncher.ui.widget.IOSBuiltInWidgetView
import kotlin.math.floor

class HomeGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    data class DragPayload(
        val sourceType: String, // "home" or "dock"
        val sourcePage: Int,
        val itemId: String,
        val appKey: String
    )

    interface Listener {
        fun onAppClick(app: AppInfo)
        fun onFolderClick(folder: HomeItem.FolderItem)
        fun onItemLongClick(item: HomeItem, anchor: View)
        fun onEmptyAreaLongClick()
        fun onDropOnEmptyCell(payload: DragPayload, targetPage: Int, cellX: Int, cellY: Int)
        fun onDropOnItem(payload: DragPayload, targetPage: Int, targetItem: HomeItem)
        fun onDragEdge(direction: Int) // -1 left, +1 right
        fun onBuiltInWidgetUpdated()
        fun onBuiltInWidgetTap(type: IOSWidgetType)
    }

    var listener: Listener? = null
    var pageIndex: Int = 0
    private var cols: Int = 4
    private var rows: Int = 6
    private var showLabels: Boolean = true
    private var editMode: Boolean = false
    private var lowRamMode: Boolean = false
    private var darkGlassTheme: Boolean = false
    private var showNotificationBadges: Boolean = true
    private var lastEdgeTime: Long = 0L

    private val itemsList = mutableListOf<HomeItem>()
    private val itemViews = mutableMapOf<View, HomeItem>()

    init {
        setOnLongClickListener {
            listener?.onEmptyAreaLongClick()
            true
        }
        setOnDragListener { _, event -> handleDragEvent(event) }
    }

    fun bind(
        pageIndex: Int,
        items: List<HomeItem>,
        settings: LauncherSettings,
        settingsStore: SettingsStore,
        editMode: Boolean,
        appRepository: AppRepository,
        iconCache: IconCacheManager,
        widgetViewProvider: (HomeItem.WidgetItem) -> AppWidgetHostView?
    ) {
        this.pageIndex = pageIndex
        this.cols = settings.gridColumns
        this.rows = settings.gridRows
        this.showLabels = settings.showLabels
        this.editMode = editMode
        this.lowRamMode = settings.lowRamMode
        this.darkGlassTheme = settings.darkGlassTheme
        this.showNotificationBadges = settings.showNotificationBadges

        itemsList.clear()
        itemsList.addAll(items)
        itemViews.clear()
        removeAllViews()

        val iconSizePx = dp(if (cols >= 5) 50 else 58)

        for (item in items) {
            val view = when (item) {
                is HomeItem.AppShortcut -> {
                    val app = appRepository.getApp(item.componentKey) ?: continue
                    createAppView(item, app, iconSizePx, appRepository, iconCache)
                }
                is HomeItem.FolderItem -> {
                    createFolderView(item, iconSizePx, appRepository, iconCache)
                }
                is HomeItem.WidgetItem -> {
                    createWidgetWrapper(item, widgetViewProvider(item))
                }
                is HomeItem.BuiltInWidgetItem -> {
                    createBuiltInWidgetWrapper(item, settingsStore)
                }
            }
            itemViews[view] = item
            addView(view)
            if (editMode && !lowRamMode && item !is HomeItem.WidgetItem && item !is HomeItem.BuiltInWidgetItem) {
                startJiggle(view)
            }
        }
        requestLayout()
    }

    private fun createAppView(
        item: HomeItem.AppShortcut,
        app: AppInfo,
        iconSizePx: Int,
        appRepository: AppRepository,
        iconCache: IconCacheManager
    ): View {
        val wrapper = FrameLayout(context)
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(4), dp(2), dp(2))
            layoutParams = FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        }

        val iv = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(iconSizePx, iconSizePx)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(iconCache.getIcon(app, appRepository, iconSizePx))
            contentDescription = app.label
        }
        col.addView(iv)

        if (showLabels) {
            val tv = TextView(context).apply {
                text = app.label
                textSize = 11.5f
                setTextColor(Color.WHITE)
                setShadowLayer(4f, 0f, 1.5f, 0xBB000000.toInt())
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(4), dp(2), 0)
            }
            col.addView(tv)
        }

        wrapper.addView(col)

        if (editMode) {
            wrapper.addView(createJiggleBadge { listener?.onItemLongClick(item, it) })
        } else if (showNotificationBadges) {
            val count = LauncherNotificationService.getCount(app.packageName)
            if (count > 0) {
                wrapper.addView(createNotificationBadge(count))
            }
        }

        wrapper.setOnClickListener {
            if (editMode) {
                listener?.onItemLongClick(item, it)
            } else {
                listener?.onAppClick(app)
            }
        }
        wrapper.setOnLongClickListener { view ->
            if (editMode) {
                startItemDrag(view, DragPayload("home", pageIndex, item.id, item.componentKey))
            } else {
                listener?.onItemLongClick(item, view)
            }
            true
        }
        return wrapper
    }

    private fun createFolderView(
        item: HomeItem.FolderItem,
        iconSizePx: Int,
        appRepository: AppRepository,
        iconCache: IconCacheManager
    ): View {
        val wrapper = FrameLayout(context)
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(4), dp(2), dp(2))
            layoutParams = FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        }

        val previewBox = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(iconSizePx, iconSizePx)
            setBackgroundResource(
                if (darkGlassTheme) R.drawable.bg_folder_preview_dark else R.drawable.bg_folder_preview
            )
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        val miniGrid = GridLayout(context).apply {
            columnCount = 3
            rowCount = 3
            layoutParams = FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT
            )
        }
        val miniSize = ((iconSizePx - dp(12)) / 3 - dp(2)).coerceAtLeast(dp(10))
        val previewApps = item.appKeys.mapNotNull { appRepository.getApp(it) }.take(9)
        for (app in previewApps) {
            val miniIv = ImageView(context).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = miniSize
                    height = miniSize
                    setMargins(dp(1), dp(1), dp(1), dp(1))
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageBitmap(iconCache.getIcon(app, appRepository, miniSize * 2))
            }
            miniGrid.addView(miniIv)
        }
        previewBox.addView(miniGrid)
        col.addView(previewBox)

        if (showLabels) {
            val tv = TextView(context).apply {
                text = item.title
                textSize = 11.5f
                setTextColor(Color.WHITE)
                setShadowLayer(4f, 0f, 1.5f, 0xBB000000.toInt())
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(4), dp(2), 0)
            }
            col.addView(tv)
        }
        wrapper.addView(col)

        if (editMode) {
            wrapper.addView(createJiggleBadge { listener?.onItemLongClick(item, it) })
        } else if (showNotificationBadges) {
            val totalCount = item.appKeys.mapNotNull { appRepository.getApp(it)?.packageName }
                .distinct()
                .sumOf { LauncherNotificationService.getCount(it) }
            if (totalCount > 0) {
                wrapper.addView(createNotificationBadge(totalCount))
            }
        }

        wrapper.setOnClickListener {
            listener?.onFolderClick(item)
        }
        wrapper.setOnLongClickListener { view ->
            if (editMode) {
                startItemDrag(view, DragPayload("home", pageIndex, item.id, ""))
            } else {
                listener?.onItemLongClick(item, view)
            }
            true
        }
        return wrapper
    }

    private fun createBuiltInWidgetWrapper(
        item: HomeItem.BuiltInWidgetItem,
        settingsStore: SettingsStore
    ): View {
        val frame = FrameLayout(context).apply {
            setPadding(dp(6), dp(6), dp(6), dp(8))
        }
        val widgetView = IOSBuiltInWidgetView.create(
            context = context,
            type = item.widgetType,
            darkGlass = darkGlassTheme,
            settingsStore = settingsStore,
            onNoteUpdated = { listener?.onBuiltInWidgetUpdated() },
            onWidgetTap = { type ->
                if (editMode) {
                    listener?.onItemLongClick(item, frame)
                } else {
                    listener?.onBuiltInWidgetTap(type)
                }
            }
        )
        widgetView.setOnLongClickListener {
            listener?.onItemLongClick(item, frame)
            true
        }
        frame.addView(
            widgetView,
            FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        if (editMode) {
            frame.addView(createJiggleBadge { listener?.onItemLongClick(item, it) })
        }
        return frame
    }

    private fun createWidgetWrapper(item: HomeItem.WidgetItem, hostView: AppWidgetHostView?): View {
        val frame = FrameLayout(context).apply {
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        if (hostView != null) {
            (hostView.parent as? ViewGroup)?.removeView(hostView)
            frame.addView(
                hostView,
                FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            )
            if (hostView is com.personal.ioslauncher.ui.widget.LauncherAppWidgetHostView) {
                hostView.onWidgetLongPress = { listener?.onItemLongClick(item, frame) }
            }
        } else {
            val placeholder = TextView(context).apply {
                text = "Widget không khả dụng"
                gravity = Gravity.CENTER
                textSize = 12f
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.bg_folder_preview)
            }
            frame.addView(placeholder)
            frame.setOnLongClickListener {
                listener?.onItemLongClick(item, it)
                true
            }
        }
        if (editMode) {
            frame.addView(createJiggleBadge { listener?.onItemLongClick(item, it) })
        }
        return frame
    }

    private fun createJiggleBadge(onClick: (View) -> Unit): TextView {
        val sz = dp(20)
        return TextView(context).apply {
            text = "−"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFF1C1C1E.toInt())
            setBackgroundResource(R.drawable.bg_jiggle_badge)
            layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.TOP or Gravity.START).apply {
                marginStart = dp(8)
                topMargin = dp(2)
            }
            setOnClickListener(onClick)
        }
    }

    private fun createNotificationBadge(count: Int): TextView {
        val label = if (count > 99) "99+" else count.toString()
        val sz = dp(20)
        return TextView(context).apply {
            text = label
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minWidth = sz
            setPadding(dp(5), 0, dp(5), 0)
            setBackgroundResource(R.drawable.bg_notification_badge)
            layoutParams = FrameLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, sz, Gravity.TOP or Gravity.END
            ).apply {
                marginEnd = dp(8)
                topMargin = dp(2)
            }
        }
    }

    private fun startJiggle(view: View) {
        val anim = RotateAnimation(
            -1.4f, 1.4f,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            duration = 135
            repeatCount = Animation.INFINITE
            repeatMode = Animation.REVERSE
        }
        view.startAnimation(anim)
    }

    private fun startItemDrag(view: View, payload: DragPayload) {
        val clip = ClipData.newPlainText("ios_launcher_item", payload.itemId)
        val shadow = DragShadowBuilder(view)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            view.startDragAndDrop(clip, shadow, payload, 0)
        } else {
            @Suppress("DEPRECATION")
            view.startDrag(clip, shadow, payload, 0)
        }
    }

    private fun handleDragEvent(event: DragEvent): Boolean {
        val payload = event.localState as? DragPayload ?: return false
        when (event.action) {
            DragEvent.ACTION_DRAG_STARTED -> return true
            DragEvent.ACTION_DRAG_LOCATION -> {
                val now = System.currentTimeMillis()
                if (now - lastEdgeTime > 700) {
                    val edgeZone = dp(28)
                    if (event.x < edgeZone) {
                        lastEdgeTime = now
                        listener?.onDragEdge(-1)
                    } else if (event.x > width - edgeZone) {
                        lastEdgeTime = now
                        listener?.onDragEdge(1)
                    }
                }
                return true
            }
            DragEvent.ACTION_DROP -> {
                if (width <= 0 || height <= 0) return false
                val cellW = (width - paddingLeft - paddingRight).toFloat() / cols
                val cellH = (height - paddingTop - paddingBottom).toFloat() / rows
                val targetX = floor((event.x - paddingLeft) / cellW).toInt().coerceIn(0, cols - 1)
                val targetY = floor((event.y - paddingTop) / cellH).toInt().coerceIn(0, rows - 1)

                val hit = itemsList.firstOrNull { item ->
                    item.id != payload.itemId &&
                        targetX in item.cellX until (item.cellX + item.spanX) &&
                        targetY in item.cellY until (item.cellY + item.spanY)
                }

                if (hit != null) {
                    listener?.onDropOnItem(payload, pageIndex, hit)
                } else {
                    listener?.onDropOnEmptyCell(payload, pageIndex, targetX, targetY)
                }
                return true
            }
            else -> return true
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)

        val innerW = (w - paddingLeft - paddingRight).coerceAtLeast(1)
        val innerH = (h - paddingTop - paddingBottom).coerceAtLeast(1)
        val cellW = innerW / cols
        val cellH = innerH / rows

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val item = itemViews[child] ?: continue
            val cw = (cellW * item.spanX.coerceAtMost(cols)).coerceAtLeast(1)
            val ch = (cellH * item.spanY.coerceAtMost(rows)).coerceAtLeast(1)
            child.measure(
                MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY)
            )
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val innerW = (r - l - paddingLeft - paddingRight).coerceAtLeast(1)
        val innerH = (b - t - paddingTop - paddingBottom).coerceAtLeast(1)
        val cellW = innerW / cols
        val cellH = innerH / rows

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val item = itemViews[child] ?: continue
            val cx = item.cellX.coerceIn(0, cols - 1)
            val cy = item.cellY.coerceIn(0, rows - 1)
            val left = paddingLeft + cx * cellW
            val top = paddingTop + cy * cellH
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
