package com.personal.ioslauncher.ui.widget

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.IOSWidgetType
import com.personal.ioslauncher.data.repo.SettingsStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object IOSBuiltInWidgetView {

    fun create(
        context: Context,
        type: IOSWidgetType,
        darkGlass: Boolean,
        settingsStore: SettingsStore,
        onNoteUpdated: () -> Unit,
        onWidgetTap: (IOSWidgetType) -> Unit = {}
    ): View {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val card = FrameLayout(context).apply {
            setBackgroundResource(if (darkGlass) R.drawable.bg_widget_dark else R.drawable.bg_widget_light)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val primaryText = if (darkGlass) Color.WHITE else Color.parseColor("#1C1C1E")
        val secondaryText = if (darkGlass) 0xB3FFFFFF.toInt() else Color.parseColor("#6E6E73")

        when (type) {
            IOSWidgetType.CLOCK_2X2 -> {
                card.setBackgroundResource(R.drawable.bg_widget_dark)
                val cal = Calendar.getInstance()
                val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(cal.time)
                val dow = vietnameseDayOfWeek(cal)
                val dateStr = "$dow, ${cal.get(Calendar.DAY_OF_MONTH)}/${cal.get(Calendar.MONTH) + 1}"

                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                col.addView(TextView(context).apply {
                    text = "GIỜ ĐỊA PHƯƠNG"
                    textSize = 10f
                    letterSpacing = 0.06f
                    setTextColor(Color.parseColor("#FF9500"))
                    typeface = Typeface.DEFAULT_BOLD
                })
                col.addView(TextView(context).apply {
                    text = timeStr
                    textSize = 40f
                    setTextColor(Color.WHITE)
                    typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                    includeFontPadding = false
                    setPadding(0, dp(4), 0, dp(2))
                })
                col.addView(TextView(context).apply {
                    text = dateStr
                    textSize = 13f
                    setTextColor(0xCCFFFFFF.toInt())
                })
                card.addView(col)
                card.setOnClickListener { onWidgetTap(type) }
            }

            IOSWidgetType.CALENDAR_2X2 -> {
                val cal = Calendar.getInstance()
                val dow = vietnameseDayOfWeek(cal).uppercase(Locale.getDefault())
                val day = cal.get(Calendar.DAY_OF_MONTH).toString()
                val monthYear = "Tháng ${cal.get(Calendar.MONTH) + 1}, ${cal.get(Calendar.YEAR)}"

                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                col.addView(TextView(context).apply {
                    text = dow
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor("#FF3B30"))
                })
                col.addView(TextView(context).apply {
                    text = day
                    textSize = 46f
                    typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                    setTextColor(primaryText)
                    includeFontPadding = false
                })
                col.addView(TextView(context).apply {
                    text = monthYear
                    textSize = 12f
                    setTextColor(secondaryText)
                })
                card.addView(col)
                card.setOnClickListener { onWidgetTap(type) }
            }

            IOSWidgetType.BATTERY_2X2 -> {
                val (pct, charging) = getBatteryStatus(context)
                val (usedMb, totalMb) = getRamUsageMb(context)
                val ringColor = when {
                    charging || pct >= 50 -> Color.parseColor("#34C759")
                    pct >= 20 -> Color.parseColor("#FFCC00")
                    else -> Color.parseColor("#FF3B30")
                }

                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                val ring = BatteryRingView(context, pct, ringColor, darkGlass, charging).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(72), dp(72))
                }
                col.addView(ring)
                col.addView(TextView(context).apply {
                    text = if (charging) "Pin $pct% • Sạc" else "Pin $pct%"
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(primaryText)
                    setPadding(0, dp(6), 0, 0)
                })
                if (totalMb > 0) {
                    col.addView(TextView(context).apply {
                        text = "RAM ${usedMb / 100f.toInt()}/${(totalMb / 1024f).let { String.format(Locale.US, "%.1f", it) }}G"
                            .replace("${usedMb / 100}", String.format(Locale.US, "%.1f", usedMb / 1024f))
                        textSize = 11f
                        setTextColor(secondaryText)
                    })
                }
                card.addView(col)
                card.setOnClickListener { onWidgetTap(type) }
            }

            IOSWidgetType.NOTES_4X2 -> {
                card.setPadding(0, 0, 0, 0)
                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                val headerBg = GradientDrawable().apply {
                    setColor(Color.parseColor("#FFCC00"))
                    val r = 22 * density
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                }
                val header = TextView(context).apply {
                    text = "Ghi chú nhanh"
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor("#1C1C1E"))
                    background = headerBg
                    setPadding(dp(16), dp(9), dp(16), dp(9))
                }
                val noteBody = TextView(context).apply {
                    text = settingsStore.getQuickNote()
                    textSize = 14f
                    setTextColor(primaryText)
                    maxLines = 4
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(16), dp(10), dp(16), dp(12))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                    )
                }
                col.addView(header)
                col.addView(noteBody)
                card.addView(col)
                card.setOnClickListener {
                    showEditNoteDialog(context, settingsStore, onNoteUpdated)
                }
            }
        }
        return card
    }

    fun showEditNoteDialog(
        context: Context,
        settingsStore: SettingsStore,
        onSaved: () -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val input = EditText(context).apply {
            setText(settingsStore.getQuickNote())
            hint = "Nhập ghi chú nhanh…"
            minLines = 3
            maxLines = 8
            gravity = Gravity.TOP or Gravity.START
            setPadding(pad, pad, pad, pad)
        }
        AlertDialog.Builder(context)
            .setTitle("Ghi chú nhanh")
            .setView(input)
            .setPositiveButton("Lưu") { _, _ ->
                settingsStore.setQuickNote(input.text.toString())
                onSaved()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    fun getBatteryStatus(context: Context): Pair<Int, Boolean> {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return 100 to false
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 100
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            pct to charging
        } catch (_: Exception) {
            100 to false
        }
    }

    fun getRamUsageMb(context: Context): Pair<Long, Long> {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return 0L to 0L
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            val total = info.totalMem / (1024L * 1024L)
            val used = (info.totalMem - info.availMem) / (1024L * 1024L)
            used to total
        } catch (_: Exception) {
            0L to 0L
        }
    }

    fun vietnameseDayOfWeek(cal: Calendar = Calendar.getInstance()): String {
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Thứ Hai"
            Calendar.TUESDAY -> "Thứ Ba"
            Calendar.WEDNESDAY -> "Thứ Tư"
            Calendar.THURSDAY -> "Thứ Năm"
            Calendar.FRIDAY -> "Thứ Sáu"
            Calendar.SATURDAY -> "Thứ Bảy"
            else -> "Chủ Nhật"
        }
    }

    private class BatteryRingView(
        context: Context,
        private val percent: Int,
        private val ringColor: Int,
        private val darkGlass: Boolean,
        private val charging: Boolean
    ) : View(context) {
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = if (darkGlass) 0x33FFFFFF else 0x22000000
        }
        private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = ringColor
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkGlass) Color.WHITE else Color.parseColor("#1C1C1E")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        private val oval = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val stroke = (width * 0.11f).coerceAtLeast(6f)
            trackPaint.strokeWidth = stroke
            progressPaint.strokeWidth = stroke
            oval.set(stroke, stroke, width - stroke, height - stroke)
            canvas.drawArc(oval, 0f, 360f, false, trackPaint)
            canvas.drawArc(oval, -90f, 360f * (percent.coerceIn(0, 100) / 100f), false, progressPaint)

            textPaint.textSize = width * 0.25f
            val fm = textPaint.fontMetrics
            val baseline = height * 0.5f - (fm.ascent + fm.descent) * 0.5f
            val label = if (charging) "⚡$percent" else "$percent"
            canvas.drawText(label, width * 0.5f, baseline, textPaint)
        }
    }
}
