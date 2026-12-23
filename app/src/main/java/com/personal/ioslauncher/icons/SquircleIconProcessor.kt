package com.personal.ioslauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import kotlin.math.roundToInt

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

    /**
     * Pure-Kotlin helper (unit testable without Android Color/Bitmap).
     * Given ARGB perimeter pixels and average luminance of opaque pixels (0f..1f),
     * returns an ARGB background color that seamlessly matches the icon edge
     * or picks a pleasing dark/light iOS tile for transparent silhouettes.
     */
    fun computeSmartBackgroundColor(
        edgePixels: List<Int>,
        contentLuminance: Float,
        isFilledShape: Boolean
    ): Int {
        if (isFilledShape && edgePixels.isNotEmpty()) {
            // Quantize RGB into buckets of 16 to find dominant edge color
            val buckets = HashMap<Int, Int>()
            val bucketR = HashMap<Int, Long>()
            val bucketG = HashMap<Int, Long>()
            val bucketB = HashMap<Int, Long>()
            for (px in edgePixels) {
                val a = (px ushr 24) and 0xFF
                if (a < 200) continue
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                val count = (buckets[key] ?: 0) + 1
                buckets[key] = count
                bucketR[key] = (bucketR[key] ?: 0L) + r
                bucketG[key] = (bucketG[key] ?: 0L) + g
                bucketB[key] = (bucketB[key] ?: 0L) + b
            }
            val best = buckets.maxByOrNull { it.value }
            if (best != null) {
                val k = best.key
                val c = best.value
                val r = (bucketR[k]!! / c).toInt().coerceIn(0, 255)
                val g = (bucketG[k]!! / c).toInt().coerceIn(0, 255)
                val b = (bucketB[k]!! / c).toInt().coerceIn(0, 255)
                return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        // Fallback for transparent silhouettes: dark tile for light icons, soft neutral for dark/colored icons
        return if (contentLuminance > 0.72f) {
            0xFF2C2C2E.toInt()
        } else {
            0xFFF2F2F7.toInt()
        }
    }

    private data class IconAnalysis(
        val bounds: Rect,
        val isFilledShape: Boolean,
        val cornersOpaque: Boolean,
        val backgroundColor: Int
    )

    private fun analyzeIconBitmap(bmp: Bitmap): IconAnalysis {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var opaqueCount = 0
        var lumaSum = 0.0

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val px = pixels[rowOffset + x]
                val a = (px ushr 24) and 0xFF
                if (a > 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    opaqueCount++
                    val r = ((px ushr 16) and 0xFF) / 255.0
                    val g = ((px ushr 8) and 0xFF) / 255.0
                    val b = (px and 0xFF) / 255.0
                    lumaSum += 0.2126 * r + 0.7152 * g + 0.0722 * b
                }
            }
        }

        if (maxX < minX || maxY < minY || opaqueCount == 0) {
            return IconAnalysis(Rect(0, 0, w, h), false, false, 0xFFF2F2F7.toInt())
        }

        val bw = (maxX - minX + 1).coerceAtLeast(1)
        val bh = (maxY - minY + 1).coerceAtLeast(1)
        val boxArea = (bw * bh).toFloat()
        val coverage = opaqueCount / boxArea
        val isFilled = coverage > 0.68f
        val avgLuma = (lumaSum / opaqueCount).toFloat()

        // Sample perimeter pixels inside the tight bounding box
        val edgePixels = ArrayList<Int>(bw * 2 + bh * 2)
        val insetX = (bw * 0.04f).toInt().coerceAtLeast(1)
        val insetY = (bh * 0.04f).toInt().coerceAtLeast(1)
        val sampleTop = (minY + insetY).coerceAtMost(maxY)
        val sampleBottom = (maxY - insetY).coerceAtLeast(minY)
        val sampleLeft = (minX + insetX).coerceAtMost(maxX)
        val sampleRight = (maxX - insetX).coerceAtLeast(minX)

        for (x in sampleLeft..sampleRight step 2) {
            edgePixels.add(pixels[sampleTop * w + x])
            edgePixels.add(pixels[sampleBottom * w + x])
        }
        for (y in sampleTop..sampleBottom step 2) {
            edgePixels.add(pixels[y * w + sampleLeft])
            edgePixels.add(pixels[y * w + sampleRight])
        }

        val cornerCheck = fun(cx: Int, cy: Int): Boolean {
            val sx = cx.coerceIn(0, w - 1)
            val sy = cy.coerceIn(0, h - 1)
            return ((pixels[sy * w + sx] ushr 24) and 0xFF) > 200
        }
        val cornersOpaque = cornerCheck(minX + insetX, minY + insetY) &&
            cornerCheck(maxX - insetX, minY + insetY) &&
            cornerCheck(minX + insetX, maxY - insetY) &&
            cornerCheck(maxX - insetX, maxY - insetY)

        val bgColor = computeSmartBackgroundColor(edgePixels, avgLuma, isFilled)
        return IconAnalysis(
            bounds = Rect(minX, minY, maxX + 1, maxY + 1),
            isFilledShape = isFilled,
            cornersOpaque = cornersOpaque,
            backgroundColor = bgColor
        )
    }

    fun render(drawable: Drawable, sizePx: Int, applySquircle: Boolean): Bitmap {
        val safeSize = sizePx.coerceAtLeast(24)
        val content = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val contentCanvas = Canvas(content)

        if (drawable is AdaptiveIconDrawable) {
            // Adaptive icons include 1/6 padding per side; -17% inset fills the squircle cleanly without edge bleed
            val inset = (-safeSize * 0.17f).toInt()
            if (drawable.background != null) {
                drawable.background.setBounds(inset, inset, safeSize - inset, safeSize - inset)
                drawable.background.draw(contentCanvas)
                drawable.foreground?.let { fg ->
                    fg.setBounds(inset, inset, safeSize - inset, safeSize - inset)
                    fg.draw(contentCanvas)
                }
            } else {
                // Missing background layer: sample foreground and fill smartly
                val temp = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
                val tempCanvas = Canvas(temp)
                drawable.foreground?.let { fg ->
                    fg.setBounds(inset, inset, safeSize - inset, safeSize - inset)
                    fg.draw(tempCanvas)
                }
                val analysis = analyzeIconBitmap(temp)
                contentCanvas.drawColor(analysis.backgroundColor)
                contentCanvas.drawBitmap(temp, 0f, 0f, null)
                temp.recycle()
            }
        } else {
            val raw = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
            val rawCanvas = Canvas(raw)
            drawable.setBounds(0, 0, safeSize, safeSize)
            drawable.draw(rawCanvas)

            if (applySquircle) {
                val analysis = analyzeIconBitmap(raw)
                val bw = analysis.bounds.width().coerceAtLeast(1)
                val bh = analysis.bounds.height().coerceAtLeast(1)
                val isNearlySquare = (bw.toFloat() / bh.toFloat()) in 0.85f..1.18f

                // Fill seamlessly with dominant perimeter color (eliminates white border around colored/round icons)
                contentCanvas.drawColor(analysis.backgroundColor)

                val targetScale = when {
                    analysis.isFilledShape && analysis.cornersOpaque && isNearlySquare -> 1.02f
                    analysis.isFilledShape -> 0.96f
                    else -> 0.76f
                }
                val maxTarget = safeSize * targetScale
                val ratio = bw.toFloat() / bh.toFloat()
                val dw: Float
                val dh: Float
                if (ratio >= 1f) {
                    dw = maxTarget
                    dh = maxTarget / ratio
                } else {
                    dh = maxTarget
                    dw = maxTarget * ratio
                }
                val left = (safeSize - dw) * 0.5f
                val top = (safeSize - dh) * 0.5f
                val dst = RectF(left, top, left + dw, top + dh)
                val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                contentCanvas.drawBitmap(raw, analysis.bounds, dst, drawPaint)
                raw.recycle()
            } else {
                contentCanvas.drawBitmap(raw, 0f, 0f, null)
                raw.recycle()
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

        val xferPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        outCanvas.drawBitmap(content, 0f, 0f, xferPaint)
        content.recycle()

        // Subtle inner rim highlight for crispness on bright/dark wallpapers
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (safeSize * 0.012f).coerceAtLeast(1f)
            color = Color.argb(24, 255, 255, 255)
        }
        outCanvas.drawPath(squircle, rimPaint)
        return output
    }
}
