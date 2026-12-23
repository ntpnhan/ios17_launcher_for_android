package com.personal.ioslauncher.ui.home

import android.app.Dialog
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Process
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.personal.ioslauncher.R

object IOSContextMenuDialog {

    data class Action(
        val label: String,
        val destructive: Boolean = false,
        val onClick: () -> Unit
    )

    fun show(
        context: Context,
        anchor: View?,
        title: String,
        iconBitmap: Bitmap? = null,
        shortcuts: List<ShortcutInfo> = emptyList(),
        launcherApps: LauncherApps? = null,
        actions: List<Action>
    ) {
        anchor?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)

        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }

        val outer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            minimumWidth = dp(260)
        }

        // Header preview card
        if (title.isNotBlank() || iconBitmap != null) {
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_context_menu)
                setPadding(dp(16), dp(12), dp(16), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            if (iconBitmap != null) {
                header.addView(ImageView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                        marginEnd = dp(12)
                    }
                    setImageBitmap(iconBitmap)
                })
            }
            header.addView(TextView(context).apply {
                text = title
                textSize = 15.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            outer.addView(header)
        }

        // Action sheet card
        val sheet = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_context_menu)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Native Android app shortcuts (up to 3)
        shortcuts.take(3).forEachIndexed { idx, sc ->
            if (idx > 0) sheet.addView(divider(context))
            val label = sc.shortLabel?.toString() ?: sc.longLabel?.toString() ?: "Phím tắt"
            sheet.addView(TextView(context).apply {
                text = "↗  $label"
                textSize = 14.5f
                setTextColor(0xFF0A84FF.toInt())
                setPadding(dp(18), dp(13), dp(18), dp(13))
                setOnClickListener {
                    dialog.dismiss()
                    try {
                        launcherApps?.startShortcut(sc, null, null)
                    } catch (_: Exception) {
                    }
                }
            })
        }
        if (shortcuts.isNotEmpty() && actions.isNotEmpty()) {
            sheet.addView(divider(context))
        }

        actions.forEachIndexed { idx, act ->
            if (idx > 0) sheet.addView(divider(context))
            sheet.addView(TextView(context).apply {
                text = act.label
                textSize = 15f
                setTextColor(if (act.destructive) Color.parseColor("#FF453A") else Color.WHITE)
                setPadding(dp(18), dp(13), dp(18), dp(13))
                setOnClickListener {
                    dialog.dismiss()
                    act.onClick()
                }
            })
        }

        outer.addView(sheet)
        dialog.setContentView(outer)
        dialog.show()
    }

    fun queryAppShortcuts(context: Context, packageName: String): List<ShortcutInfo> {
        return try {
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                ?: return emptyList()
            if (!la.hasShortcutHostPermission()) return emptyList()
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                )
            }
            la.getShortcuts(query, Process.myUserHandle()) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun divider(context: Context): View = View(context).apply {
        setBackgroundColor(0x28FFFFFF)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 1
        )
    }
}
