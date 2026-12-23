package com.personal.ioslauncher.ui.today

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.personal.ioslauncher.IOSLauncherApp
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.IOSWidgetType
import com.personal.ioslauncher.ui.home.LauncherActivity
import com.personal.ioslauncher.ui.widget.IOSBuiltInWidgetView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class TodayViewFragment : Fragment() {

    private var container: LinearLayout? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val scroll = ScrollView(requireContext()).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val col = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(24))
        }
        this.container = col
        scroll.addView(col)
        return scroll
    }

    override fun onResume() {
        super.onResume()
        refreshContent()
    }

    fun refreshContent() {
        val ctx = context ?: return
        val col = container ?: return
        val app = ctx.applicationContext as IOSLauncherApp
        val settings = app.settingsStore.loadSettings()
        val host = activity as? LauncherActivity

        col.removeAllViews()

        // Search pill opening Spotlight
        val searchPill = TextView(ctx).apply {
            text = "⌕  ${getString(R.string.search_hint)}"
            textSize = 15f
            setTextColor(Color.WHITE)
            setBackgroundResource(if (settings.darkGlassTheme) R.drawable.bg_search_pill_dark else R.drawable.bg_search_pill)
            setPadding(dp(16), dp(11), dp(16), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) }
            setOnClickListener { host?.openSpotlight() }
        }
        col.addView(searchPill)

        // Large clock + Vietnamese date header
        val cal = Calendar.getInstance()
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(cal.time)
        val dateStr = "${IOSBuiltInWidgetView.vietnameseDayOfWeek(cal)}, ${cal.get(Calendar.DAY_OF_MONTH)} tháng ${cal.get(Calendar.MONTH) + 1}"

        col.addView(TextView(ctx).apply {
            text = timeStr
            textSize = 48f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setTextColor(Color.WHITE)
            setShadowLayer(6f, 0f, 2f, 0x88000000.toInt())
            includeFontPadding = false
        })
        col.addView(TextView(ctx).apply {
            text = dateStr
            textSize = 16f
            setTextColor(0xEEFFFFFF.toInt())
            setShadowLayer(4f, 0f, 1f, 0x88000000.toInt())
            setPadding(0, dp(2), 0, dp(18))
        })

        // Row: Calendar 2x2 + Battery & RAM 2x2
        val widgetRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(156)
            ).apply { bottomMargin = dp(14) }
        }
        val calCard = IOSBuiltInWidgetView.create(
            ctx, IOSWidgetType.CALENDAR_2X2, settings.darkGlassTheme, app.settingsStore, { refreshContent() }
        )
        val batCard = IOSBuiltInWidgetView.create(
            ctx, IOSWidgetType.BATTERY_2X2, settings.darkGlassTheme, app.settingsStore, { refreshContent() }
        )
        widgetRow.addView(calCard, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
            marginEnd = dp(8)
        })
        widgetRow.addView(batCard, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
            marginStart = dp(8)
        })
        col.addView(widgetRow)

        // Quick Notes widget
        val noteCard = IOSBuiltInWidgetView.create(
            ctx, IOSWidgetType.NOTES_4X2, settings.darkGlassTheme, app.settingsStore, { refreshContent() }
        )
        col.addView(noteCard, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(136)
        ).apply { bottomMargin = dp(14) })

        // Suggested apps card (4 apps)
        val visible = app.appRepository.getVisibleCachedApps()
        val recent = app.settingsStore.getRecentApps().mapNotNull { app.appRepository.getApp(it) }
            .filter { it in visible }
        val suggested = (recent + visible).distinctBy { it.componentKey }.take(4)

        if (suggested.isNotEmpty()) {
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(if (settings.darkGlassTheme) R.drawable.bg_widget_dark else R.drawable.bg_widget_light)
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            val labelColor = if (settings.darkGlassTheme) Color.WHITE else Color.parseColor("#1C1C1E")
            card.addView(TextView(ctx).apply {
                text = "Gợi ý ứng dụng"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(labelColor)
                setPadding(dp(4), 0, dp(4), dp(10))
            })
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val iconSz = dp(52)
            for (a in suggested) {
                val itemCol = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { host?.launchApp(a) }
                }
                itemCol.addView(ImageView(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(iconSz, iconSz)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageBitmap(app.iconCacheManager.getIcon(a, app.appRepository, iconSz))
                })
                itemCol.addView(TextView(ctx).apply {
                    text = a.label
                    textSize = 11.5f
                    setTextColor(labelColor)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setPadding(dp(2), dp(4), dp(2), 0)
                })
                row.addView(itemCol)
            }
            card.addView(row)
            col.addView(card)
        }
    }

    override fun onDestroyView() {
        container = null
        super.onDestroyView()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
