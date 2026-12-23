package com.personal.ioslauncher.ui.home

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.repo.AppRepository
import com.personal.ioslauncher.icons.IconCacheManager
import com.personal.ioslauncher.service.LauncherNotificationService

class DockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    interface Listener {
        fun onDockAppClick(app: AppInfo)
        fun onDockAppLongClick(app: AppInfo, anchor: View)
        fun onDockItemDropped(sourceType: String, sourceId: String, appKey: String)
    }

    var listener: Listener? = null

    private val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        val padH = dp(12)
        val padV = dp(10)
        setPadding(padH, padV, padH, padV)
    }

    init {
        setBackgroundResource(R.drawable.bg_dock_glass)
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        setOnDragListener { _, event -> handleDrag(event) }
    }

    fun bind(
        dockKeys: List<String>,
        appRepository: AppRepository,
        iconCache: IconCacheManager,
        editMode: Boolean,
        lowRamMode: Boolean,
        darkGlass: Boolean = false,
        showBadges: Boolean = true
    ) {
        setBackgroundResource(if (darkGlass) R.drawable.bg_dock_glass_dark else R.drawable.bg_dock_glass)
        row.removeAllViews()
        val iconSizePx = dp(58)
        for (key in dockKeys.take(4)) {
            val app = appRepository.getApp(key) ?: continue
            val slot = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
            }
            val iv = ImageView(context).apply {
                val lp = LayoutParams(iconSizePx, iconSizePx, Gravity.CENTER)
                layoutParams = lp
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageBitmap(iconCache.getIcon(app, appRepository, iconSizePx))
                contentDescription = app.label
                setOnClickListener { listener?.onDockAppClick(app) }
                setOnLongClickListener {
                    listener?.onDockAppLongClick(app, it)
                    true
                }
            }
            slot.addView(iv)

            if (editMode) {
                val badge = TextView(context).apply {
                    text = "−"
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor("#1C1C1E"))
                    setBackgroundResource(R.drawable.bg_jiggle_badge)
                    val sz = dp(20)
                    layoutParams = LayoutParams(sz, sz, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                        marginEnd = dp(22)
                    }
                    setOnClickListener { listener?.onDockAppLongClick(app, it) }
                }
                slot.addView(badge)
                if (!lowRamMode) {
                    slot.animate().rotation(1.2f).setDuration(120).start()
                }
            } else {
                slot.rotation = 0f
                if (showBadges) {
                    val count = LauncherNotificationService.getCount(app.packageName)
                    if (count > 0) {
                        slot.addView(createNotificationBadge(count))
                    }
                }
            }

            row.addView(slot)
        }

        if (row.childCount == 0) {
            val placeholder = TextView(context).apply {
                text = "Kéo ứng dụng vào Dock"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(Color.WHITE)
                alpha = 0.7f
                ellipsize = TextUtils.TruncateAt.END
                maxLines = 1
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, dp(16))
            }
            row.addView(placeholder)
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
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, sz, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                marginStart = dp(22)
            }
        }
    }

    private fun handleDrag(event: DragEvent): Boolean {
        return when (event.action) {
            DragEvent.ACTION_DRAG_STARTED -> true
            DragEvent.ACTION_DRAG_ENTERED -> {
                alpha = 0.85f
                true
            }
            DragEvent.ACTION_DRAG_EXITED, DragEvent.ACTION_DRAG_ENDED -> {
                alpha = 1f
                true
            }
            DragEvent.ACTION_DROP -> {
                alpha = 1f
                val data = event.localState as? HomeGridView.DragPayload ?: return false
                if (data.appKey.isNotEmpty()) {
                    listener?.onDockItemDropped(data.sourceType, data.itemId, data.appKey)
                    true
                } else {
                    false
                }
            }
            else -> true
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
