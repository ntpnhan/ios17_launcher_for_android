package com.personal.ioslauncher.ui.home

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.model.HomeItem
import com.personal.ioslauncher.data.repo.AppRepository
import com.personal.ioslauncher.icons.IconCacheManager

object FolderOverlayDialog {

    fun show(
        context: Context,
        folder: HomeItem.FolderItem,
        appRepository: AppRepository,
        iconCache: IconCacheManager,
        onLaunchApp: (AppInfo) -> Unit,
        onRename: (String) -> Unit,
        onRemoveApp: (String) -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundResource(R.drawable.bg_folder_dialog)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            minimumWidth = dp(300)
        }

        val titleEdit = EditText(context).apply {
            setText(folder.title)
            setTextColor(Color.WHITE)
            setHintTextColor(0x88FFFFFF.toInt())
            hint = context.getString(R.string.folder_default_name)
            textSize = 20f
            gravity = Gravity.CENTER
            background = null
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
        }
        root.addView(titleEdit)

        val grid = GridLayout(context).apply {
            columnCount = 3
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }

        val iconSize = dp(60)
        val apps = folder.appKeys.mapNotNull { appRepository.getApp(it) }
        for (app in apps) {
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(86)
                }
            }
            val iv = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageBitmap(iconCache.getIcon(app, appRepository, iconSize))
            }
            val tv = TextView(context).apply {
                text = app.label
                textSize = 12f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(4), 0, 0)
            }
            cell.addView(iv)
            cell.addView(tv)
            cell.setOnClickListener {
                dialog.dismiss()
                onLaunchApp(app)
            }
            cell.setOnLongClickListener {
                dialog.dismiss()
                onRemoveApp(app.componentKey)
                true
            }
            grid.addView(cell)
        }
        root.addView(grid)

        val hint = TextView(context).apply {
            text = "Nhấn giữ để đưa ứng dụng ra màn hình chính"
            textSize = 11f
            setTextColor(0x99FFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        root.addView(hint)

        dialog.setOnDismissListener {
            val newTitle = titleEdit.text.toString().trim().ifEmpty { "Thư mục" }
            if (newTitle != folder.title) {
                onRename(newTitle)
            }
        }

        dialog.setContentView(root)
        dialog.show()
    }
}
