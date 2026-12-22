package com.personal.ioslauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable

object SquircleIconProcessor {

    /**
     * Smooth iOS-like continuous-curvature squircle path inside [rect].
     */
    fun createSquirclePath(rect: RectF): Path {
        val w = rect.width()
        val h = rect.height()
        val l = rect.left
        val t = rect.top
        val r = rect.right
        val b = rect.bottom
        val cx = l + w * 0.5f
        val cy = t + h * 0.5f
        // Superellipse handle approximation (~0.23 corner feel with continuous curve)
        val c = 0.08f
        val path = Path()
        path.moveTo(cx, t)
        path.cubicTo(l + w * (1f - c), t, r, t + h * c, r, cy)
        path.cubicTo(r, t + h * (1f - c), l + w * (1f - c), b, cx, b)
        path.cubicTo(l + w * c, b, l, t + h * (1f - c), l, cy)
        path.cubicTo(l, t + h * c, l + w * c, t, cx, t)
        path.close()
        return path
    }

    fun render(drawable: Drawable, sizePx: Int, applySquircle: Boolean): Bitmap {
        val safeSize = sizePx.coerceAtLeast(24)
        val content = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val contentCanvas = Canvas(content)

        if (drawable is AdaptiveIconDrawable) {
            // Adaptive icons include 1/6 padding per side for parallax; scale slightly to fill cleanly
            val inset = (-safeSize * 0.14f).toInt()
            drawable.background?.let { bg ->
                bg.setBounds(inset, inset, safeSize - inset, safeSize - inset)
                bg.draw(contentCanvas)
            }
            drawable.foreground?.let { fg ->
                fg.setBounds(inset, inset, safeSize - inset, safeSize - inset)
                fg.draw(contentCanvas)
            }
        } else {
            val w = drawable.intrinsicWidth
            val h = drawable.intrinsicHeight
            if (applySquircle) {
                // Draw clean white base so transparent legacy icons look unified like iOS tiles
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                contentCanvas.drawRect(0f, 0f, safeSize.toFloat(), safeSize.toFloat(), bgPaint)

                val padding = (safeSize * 0.06f).toInt()
                val avail = safeSize - padding * 2
                if (w > 0 && h > 0) {
                    val ratio = w.toFloat() / h.toFloat()
                    val dw: Int
                    val dh: Int
                    if (ratio >= 1f) {
                        dw = avail
                        dh = (avail / ratio).toInt()
                    } else {
                        dh = avail
                        dw = (avail * ratio).toInt()
                    }
                    val left = (safeSize - dw) / 2
                    val top = (safeSize - dh) / 2
                    drawable.setBounds(left, top, left + dw, top + dh)
                } else {
                    drawable.setBounds(padding, padding, safeSize - padding, safeSize - padding)
                }
                drawable.draw(contentCanvas)
            } else {
                drawable.setBounds(0, 0, safeSize, safeSize)
                drawable.draw(contentCanvas)
            }
        }

        if (!applySquircle) return content

        val output = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(output)
        val squircle = createSquirclePath(RectF(0f, 0f, safeSize.toFloat(), safeSize.toFloat()))

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
        }
        outCanvas.drawPath(squircle, maskPaint)

        val xferPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        outCanvas.drawBitmap(content, 0f, 0f, xferPaint)
        content.recycle()

        // Subtle inner rim highlight for crispness on bright/dark wallpapers
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (safeSize * 0.012f).coerceAtLeast(1f)
            color = Color.argb(28, 255, 255, 255)
        }
        outCanvas.drawPath(squircle, rimPaint)
        return output
    }
}
