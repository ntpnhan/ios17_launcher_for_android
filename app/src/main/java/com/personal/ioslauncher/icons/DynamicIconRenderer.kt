package com.personal.ioslauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

object DynamicIconRenderer {

    fun renderCalendarIcon(sizePx: Int, applySquircle: Boolean): Bitmap {
        val safe = sizePx.coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(safe, safe, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cal = Calendar.getInstance()
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).toString()
        val dayOfWeek = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "THỨ 2"
            Calendar.TUESDAY -> "THỨ 3"
            Calendar.WEDNESDAY -> "THỨ 4"
            Calendar.THURSDAY -> "THỨ 5"
            Calendar.FRIDAY -> "THỨ 6"
            Calendar.SATURDAY -> "THỨ 7"
            else -> "CN"
        }

        if (applySquircle) {
            val path = SquircleIconProcessor.createSquirclePath(
                RectF(0f, 0f, safe.toFloat(), safe.toFloat())
            )
            canvas.save()
            canvas.clipPath(path)
        }

        // White background
        canvas.drawColor(Color.WHITE)

        // Day of week in iOS red
        val dowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF3B30")
            textSize = safe * 0.175f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(dayOfWeek, safe * 0.5f, safe * 0.30f, dowPaint)

        // Day number
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1C1E")
            textSize = safe * 0.54f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        val yPos = safe * 0.80f
        canvas.drawText(dayOfMonth, safe * 0.5f, yPos, numPaint)

        if (applySquircle) {
            canvas.restore()
        }
        return bmp
    }

    fun renderClockIcon(sizePx: Int, showSeconds: Boolean, applySquircle: Boolean): Bitmap {
        val safe = sizePx.coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(safe, safe, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = safe * 0.5f
        val cy = safe * 0.5f

        if (applySquircle) {
            val path = SquircleIconProcessor.createSquirclePath(
                RectF(0f, 0f, safe.toFloat(), safe.toFloat())
            )
            canvas.save()
            canvas.clipPath(path)
        }

        // Dark outer tile
        canvas.drawColor(Color.parseColor("#1C1C1E"))

        // White dial face
        val dialRadius = safe * 0.42f
        val dialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, dialRadius, dialPaint)

        // Numerals 1..12
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1C1E")
            textSize = safe * 0.11f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val numRadius = dialRadius * 0.78f
        val fontMetrics = numPaint.fontMetrics
        val baselineOffset = -(fontMetrics.ascent + fontMetrics.descent) / 2f
        for (h in 1..12) {
            val angle = Math.toRadians((h * 30 - 90).toDouble())
            val nx = cx + (numRadius * cos(angle)).toFloat()
            val ny = cy + (numRadius * sin(angle)).toFloat() + baselineOffset
            canvas.drawText(h.toString(), nx, ny, numPaint)
        }

        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)

        // Hour hand
        val hourAngle = Math.toRadians(((hour + minute / 60f) * 30f - 90f).toDouble())
        val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1C1E")
            strokeWidth = safe * 0.040f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            cx, cy,
            cx + (dialRadius * 0.50f * cos(hourAngle)).toFloat(),
            cy + (dialRadius * 0.50f * sin(hourAngle)).toFloat(),
            hourPaint
        )

        // Minute hand
        val minAngle = Math.toRadians(((minute + second / 60f) * 6f - 90f).toDouble())
        val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1C1E")
            strokeWidth = safe * 0.028f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            cx, cy,
            cx + (dialRadius * 0.76f * cos(minAngle)).toFloat(),
            cy + (dialRadius * 0.76f * sin(minAngle)).toFloat(),
            minPaint
        )

        if (showSeconds) {
            val secAngle = Math.toRadians((second * 6f - 90f).toDouble())
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF9500")
                strokeWidth = safe * 0.016f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(
                cx, cy,
                cx + (dialRadius * 0.85f * cos(secAngle)).toFloat(),
                cy + (dialRadius * 0.85f * sin(secAngle)).toFloat(),
                secPaint
            )
        }

        // Center pivot
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (showSeconds) Color.parseColor("#FF9500") else Color.parseColor("#1C1C1E")
        }
        canvas.drawCircle(cx, cy, safe * 0.032f, centerPaint)

        if (applySquircle) {
            canvas.restore()
        }
        return bmp
    }
}
