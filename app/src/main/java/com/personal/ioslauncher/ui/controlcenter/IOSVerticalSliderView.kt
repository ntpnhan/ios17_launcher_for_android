package com.personal.ioslauncher.ui.controlcenter

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Authentic iOS 17 vertical pill slider for Brightness and Volume inside Control Center.
 */
class IOSVerticalSliderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var iconText: String = "☀"
        set(value) {
            field = value
            invalidate()
        }

    var progress: Int = 50
        set(value) {
            val clamped = value.coerceIn(0, 100)
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    var onProgressChanged: ((progress: Int, fromUser: Boolean) -> Unit)? = null

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x663A3A3C
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xF2FFFFFF.toInt()
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * resources.displayMetrics.density * 0.6f
        color = 0x2EFFFFFF
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()
    private val clipPath = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val radius = 22f * resources.displayMetrics.density
        rect.set(0f, 0f, w, h)
        clipPath.reset()
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        // Dark translucent track
        canvas.drawRect(rect, trackPaint)

        // White fill rising from bottom
        val fillRatio = progress / 100f
        val fillTop = h * (1f - fillRatio)
        canvas.drawRect(0f, fillTop, w, h, fillPaint)

        // Icon near bottom center switches dark/light based on fill height
        iconPaint.textSize = (w * 0.34f).coerceIn(16f, 28f * resources.displayMetrics.density)
        val iconCenterY = h - 22f * resources.displayMetrics.density
        val fm = iconPaint.fontMetrics
        val baseline = iconCenterY - (fm.ascent + fm.descent) * 0.5f
        iconPaint.color = if (fillTop <= iconCenterY) Color.parseColor("#1C1C1E") else Color.WHITE
        canvas.drawText(iconText, w * 0.5f, baseline, iconPaint)

        canvas.restore()
        canvas.drawRoundRect(rect, radius, radius, strokePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val h = height.toFloat().coerceAtLeast(1f)
                val ratio = 1f - (event.y / h).coerceIn(0f, 1f)
                val next = (ratio * 100f).toInt().coerceIn(0, 100)
                if (next != progress) {
                    progress = next
                    onProgressChanged?.invoke(progress, true)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }
}
