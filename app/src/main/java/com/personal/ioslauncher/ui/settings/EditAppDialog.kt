package com.personal.ioslauncher.ui.settings

import android.content.Context
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import com.personal.ioslauncher.data.model.AppInfo

object EditAppDialog {

    fun show(
        context: Context,
        app: AppInfo,
        hasCustomIcon: Boolean,
        onSaveLabel: (String?) -> Unit,
        onPickIcon: () -> Unit,
        onResetIcon: () -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }

        val input = EditText(context).apply {
            setText(app.label)
            hint = "Tên hiển thị"
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        container.addView(input)

        val dialogRef = arrayOfNulls<AlertDialog>(1)

        val pickBtn = Button(context).apply {
            text = "Chọn ảnh icon từ thư viện"
            isAllCaps = false
            setOnClickListener {
                dialogRef[0]?.dismiss()
                onPickIcon()
            }
        }
        container.addView(pickBtn)

        if (hasCustomIcon) {
            val resetBtn = Button(context).apply {
                text = "Khôi phục icon mặc định"
                isAllCaps = false
                setOnClickListener {
                    dialogRef[0]?.dismiss()
                    onResetIcon()
                }
            }
            container.addView(resetBtn)
        }

        dialogRef[0] = AlertDialog.Builder(context)
            .setTitle("Sửa ứng dụng")
            .setView(container)
            .setPositiveButton("Lưu") { _, _ ->
                val newLabel = input.text.toString().trim()
                onSaveLabel(newLabel.ifEmpty { null })
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
}
