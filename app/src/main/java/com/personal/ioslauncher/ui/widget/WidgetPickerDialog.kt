package com.personal.ioslauncher.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog

object WidgetPickerDialog {

    fun show(
        context: Context,
        gridCols: Int,
        gridRows: Int,
        onSelected: (provider: AppWidgetProviderInfo, spanX: Int, spanY: Int) -> Unit
    ) {
        val manager = AppWidgetManager.getInstance(context)
        val providers = try {
            manager.installedProviders
                .sortedBy { it.loadLabel(context.packageManager).lowercase() }
        } catch (_: Exception) {
            emptyList()
        }

        if (providers.isEmpty()) {
            AlertDialog.Builder(context)
                .setTitle("Thêm Widget")
                .setMessage("Không tìm thấy widget nào trên thiết bị.")
                .setPositiveButton("Đóng", null)
                .show()
            return
        }

        val density = context.resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        val dialogRef = arrayOfNulls<AlertDialog>(1)
        val cellDp = 72f

        for (info in providers) {
            val label = info.loadLabel(context.packageManager)
            val spanX = ((info.minWidth / density + 30f) / cellDp).toInt().coerceIn(1, gridCols)
            val spanY = ((info.minHeight / density + 30f) / cellDp).toInt().coerceIn(1, gridRows)

            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (10 * density).toInt(), 0, (10 * density).toInt())
                isClickable = true
                isFocusable = true
                setBackgroundResource(android.R.drawable.list_selector_background)
            }

            val icon = ImageView(context).apply {
                val sz = (40 * density).toInt()
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                    marginEnd = (12 * density).toInt()
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                val preview = try {
                    info.loadPreviewImage(context, context.resources.displayMetrics.densityDpi)
                        ?: info.loadIcon(context, context.resources.displayMetrics.densityDpi)
                } catch (_: Exception) {
                    null
                }
                setImageDrawable(preview)
            }

            val textCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val title = TextView(context).apply {
                text = label
                textSize = 15f
                setTextColor(0xFF1C1C1E.toInt())
            }
            val sub = TextView(context).apply {
                text = "${info.provider.packageName}  •  ${spanX}×${spanY}"
                textSize = 12f
                setTextColor(0xFF6E6E73.toInt())
            }
            textCol.addView(title)
            textCol.addView(sub)

            row.addView(icon)
            row.addView(textCol)
            row.setOnClickListener {
                dialogRef[0]?.dismiss()
                onSelected(info, spanX, spanY)
            }
            container.addView(row)
        }

        val scroll = ScrollView(context).apply { addView(container) }
        dialogRef[0] = AlertDialog.Builder(context)
            .setTitle("Chọn Widget")
            .setView(scroll)
            .setNegativeButton("Hủy", null)
            .show()
    }
}
