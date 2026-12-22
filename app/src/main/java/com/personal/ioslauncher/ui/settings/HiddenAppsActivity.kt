package com.personal.ioslauncher.ui.settings

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.personal.ioslauncher.IOSLauncherApp
import com.personal.ioslauncher.R
import kotlinx.coroutines.launch

class HiddenAppsActivity : AppCompatActivity() {

    private lateinit var listContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.ios_bg_grouped))
            setPadding(dp(16), dp(20), dp(16), dp(16))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }
        val backBtn = TextView(this).apply {
            text = "‹ Cài đặt"
            textSize = 16f
            setTextColor(getColor(R.color.ios_blue))
            setPadding(0, dp(4), dp(16), dp(4))
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = getString(R.string.hidden_apps_title)
            textSize = 20f
            setTextColor(getColor(R.color.ios_text_primary))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        header.addView(backBtn)
        header.addView(title)
        root.addView(header)

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_settings_group)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val scroll = ScrollView(this).apply {
            addView(listContainer)
        }
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(root)
        refreshList()
    }

    private fun refreshList() {
        val app = application as IOSLauncherApp
        lifecycleScope.launch {
            val all = app.appRepository.loadApps(includeHidden = true)
            val hiddenKeys = app.settingsStore.getHiddenApps()
            val hiddenApps = all.filter { it.componentKey in hiddenKeys }

            listContainer.removeAllViews()
            if (hiddenApps.isEmpty()) {
                listContainer.addView(TextView(this@HiddenAppsActivity).apply {
                    text = "Chưa có ứng dụng nào bị ẩn."
                    textSize = 14f
                    setTextColor(getColor(R.color.ios_text_secondary))
                    gravity = Gravity.CENTER
                    setPadding(dp(12), dp(24), dp(12), dp(24))
                })
                return@launch
            }

            val iconSz = dp(40)
            for (info in hiddenApps) {
                val row = LinearLayout(this@HiddenAppsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                }
                val iv = ImageView(this@HiddenAppsActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(iconSz, iconSz).apply {
                        marginEnd = dp(12)
                    }
                    setImageBitmap(app.iconCacheManager.getIcon(info, app.appRepository, iconSz))
                }
                val tv = TextView(this@HiddenAppsActivity).apply {
                    text = info.label
                    textSize = 15f
                    setTextColor(getColor(R.color.ios_text_primary))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val btn = Button(this@HiddenAppsActivity).apply {
                    text = "Hiện lại"
                    isAllCaps = false
                    setTextColor(Color.WHITE)
                    setBackgroundColor(getColor(R.color.ios_blue))
                    setOnClickListener {
                        app.settingsStore.setAppHidden(info.componentKey, false)
                        setResult(RESULT_OK)
                        refreshList()
                    }
                }
                row.addView(iv)
                row.addView(tv)
                row.addView(btn)
                listContainer.addView(row)
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
