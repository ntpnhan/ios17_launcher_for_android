package com.personal.ioslauncher.ui.settings

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.personal.ioslauncher.IOSLauncherApp
import com.personal.ioslauncher.R

class SettingsActivity : AppCompatActivity() {

    private lateinit var app: IOSLauncherApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as IOSLauncherApp
        renderUI()
    }

    override fun onResume() {
        super.onResume()
        renderUI()
    }

    private fun renderUI() {
        val settings = app.settingsStore.loadSettings()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.ios_bg_grouped))
            setPadding(dp(16), dp(20), dp(16), dp(16))
        }

        // Top bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }
        val backBtn = TextView(this).apply {
            text = "‹ Trang chủ"
            textSize = 16f
            setTextColor(getColor(R.color.ios_blue))
            setPadding(0, dp(4), dp(16), dp(4))
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = getString(R.string.settings_title)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(getColor(R.color.ios_text_primary))
        }
        header.addView(backBtn)
        header.addView(title)
        root.addView(header)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Group 1: Default launcher
        val g1 = createGroup()
        g1.addView(createActionRow("Đặt làm Launcher mặc định", "Mở cài đặt màn hình chính Android") {
            try {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Không thể mở cài đặt Launcher mặc định", Toast.LENGTH_SHORT).show()
            }
        })
        content.addView(g1)

        // Group 2: Icons (4 layers)
        content.addView(createSectionLabel("BIỂU TƯỢNG (ICON)"))
        val g2 = createGroup()
        g2.addView(createSwitchRow(
            "Dùng icon hệ thống iOS tích hợp",
            "Áp dụng bộ vector iOS + Lịch & Đồng hồ động",
            settings.useBuiltInIcons
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(useBuiltInIcons = checked))
            app.iconCacheManager.clearCache()
            setResult(RESULT_OK)
        })
        g2.addView(createDivider())
        g2.addView(createSwitchRow(
            "Tự động bo góc Squircle kiểu iOS",
            "Đồng bộ hình dáng icon cho mọi ứng dụng",
            settings.squircleMask
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(squircleMask = checked))
            app.iconCacheManager.clearCache()
            setResult(RESULT_OK)
        })
        g2.addView(createDivider())
        val packSubtitle = if (settings.iconPackPackage.isEmpty()) "Mặc định (Không dùng)" else settings.iconPackPackage
        g2.addView(createActionRow("Gói icon bên ngoài (Icon Pack)", packSubtitle) {
            showIconPackPicker()
        })
        g2.addView(createDivider())
        g2.addView(createSwitchRow(
            "Chủ đề kính tối (Dark Glass)",
            "Áp dụng cho Dock, Thư mục, Widget iOS",
            settings.darkGlassTheme
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(darkGlassTheme = checked))
            setResult(RESULT_OK)
        })
        g2.addView(createDivider())
        g2.addView(createActionRow("Đổi hình nền", "Mở bộ chọn hình nền của máy") {
            try {
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Chọn hình nền"))
            } catch (_: Exception) {
                Toast.makeText(this, "Không mở được trình chọn hình nền", Toast.LENGTH_SHORT).show()
            }
        })
        content.addView(g2)

        // Group 3: Layout
        content.addView(createSectionLabel("BỐ CỤC & TÍNH NĂNG iOS 17"))
        val g3 = createGroup()
        g3.addView(createActionRow(
            "Lưới biểu tượng",
            "${settings.gridColumns} cột × ${settings.gridRows} hàng"
        ) {
            showGridPicker()
        })
        g3.addView(createDivider())
        g3.addView(createSwitchRow(
            "Trang Today View (bên trái)",
            "Hiển thị Đồng hồ, Pin/RAM, Ghi chú nhanh",
            settings.enableTodayView
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(enableTodayView = checked))
            setResult(RESULT_OK)
        })
        g3.addView(createDivider())
        g3.addView(createSwitchRow(
            "Chấm đỏ thông báo (Badges)",
            "Hiển thị số thông báo trên icon ứng dụng",
            settings.showNotificationBadges
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(showNotificationBadges = checked))
            setResult(RESULT_OK)
        })
        g3.addView(createDivider())
        val notifGranted = com.personal.ioslauncher.service.LauncherNotificationService.isPermissionGranted(this)
        g3.addView(createActionRow(
            "Quyền đọc thông báo (Badges & Cover Sheet)",
            if (notifGranted) "Đã cấp quyền" else "Chưa cấp quyền — chạm để bật"
        ) {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Không mở được cài đặt thông báo", Toast.LENGTH_SHORT).show()
            }
        })
        g3.addView(createDivider())
        val overlayGranted = Settings.canDrawOverlays(this)
        g3.addView(createSwitchRow(
            "Kéo từ cạnh trên kiểu iOS (mọi ứng dụng)",
            if (overlayGranted) "Vuốt góc trên trái/phải ngay cả khi đang mở app khác"
            else "Cần cấp quyền hiển thị trên ứng dụng khác",
            settings.enableTopEdgeOverlay && overlayGranted
        ) { checked ->
            if (checked && !Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Hãy bật quyền 'Hiển thị trên ứng dụng khác'", Toast.LENGTH_LONG).show()
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:$packageName")
                        )
                    )
                } catch (_: Exception) {
                }
                renderUI()
            } else {
                app.settingsStore.saveSettings(
                    app.settingsStore.loadSettings().copy(enableTopEdgeOverlay = checked)
                )
                com.personal.ioslauncher.service.TopEdgeGestureService.sync(this, checked)
                setResult(RESULT_OK)
                renderUI()
            }
        })
        g3.addView(createDivider())
        val writeSettingsGranted = Settings.System.canWrite(this)
        g3.addView(createActionRow(
            "Quyền chỉnh độ sáng & khóa xoay",
            if (writeSettingsGranted) "Đã cấp quyền" else "Chưa cấp quyền — chạm để bật"
        ) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        android.net.Uri.parse("package:$packageName")
                    )
                )
            } catch (_: Exception) {
                Toast.makeText(this, "Không mở được cài đặt hệ thống", Toast.LENGTH_SHORT).show()
            }
        })
        g3.addView(createDivider())
        g3.addView(createSwitchRow(
            "Hiện tên ứng dụng",
            "Hiển thị nhãn bên dưới biểu tượng",
            settings.showLabels
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(showLabels = checked))
            setResult(RESULT_OK)
        })
        g3.addView(createDivider())
        g3.addView(createSwitchRow(
            "Khóa bố cục",
            "Ngăn kéo thả nhầm biểu tượng",
            settings.lockLayout
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(lockLayout = checked))
            setResult(RESULT_OK)
        })
        g3.addView(createDivider())
        val hiddenCount = app.settingsStore.getHiddenApps().size
        g3.addView(createActionRow("Ứng dụng đã ẩn", "$hiddenCount ứng dụng") {
            startActivity(Intent(this, HiddenAppsActivity::class.java))
            setResult(RESULT_OK)
        })
        g3.addView(createDivider())
        g3.addView(createActionRow("Đặt lại bố cục mặc định", "Sắp xếp lại toàn bộ trang và Dock") {
            AlertDialog.Builder(this)
                .setTitle("Đặt lại bố cục?")
                .setMessage("Thao tác này sẽ xóa các thư mục và vị trí sắp xếp hiện tại.")
                .setPositiveButton("Đặt lại") { _, _ ->
                    app.layoutStorage.deleteLayout()
                    setResult(RESULT_OK)
                    Toast.makeText(this, "Đã đặt lại bố cục", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Hủy", null)
                .show()
        })
        content.addView(g3)

        // Group 4: Performance for older Android devices
        content.addView(createSectionLabel("HIỆU NĂNG MÁY CŨ (VSMART JOY 3)"))
        val g4 = createGroup()
        val detectedNote = if (app.settingsStore.isDetectedLowRam()) {
            "Tự động bật cho máy RAM thấp • Tắt hiệu ứng rung nặng"
        } else {
            "Tắt hiệu ứng rung để tiết kiệm RAM & pin"
        }
        g4.addView(createSwitchRow(
            "Chế độ tiết kiệm RAM",
            detectedNote,
            settings.lowRamMode
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(lowRamMode = checked))
            setResult(RESULT_OK)
        })
        g4.addView(createDivider())
        g4.addView(createSwitchRow(
            "Kim giây đồng hồ động",
            "Tắt để tiết kiệm pin hơn trên máy cũ",
            settings.showClockSecondHand
        ) { checked ->
            app.settingsStore.saveSettings(app.settingsStore.loadSettings().copy(showClockSecondHand = checked))
            app.iconCacheManager.clearCache()
            setResult(RESULT_OK)
        })
        content.addView(g4)

        val footer = TextView(this).apply {
            text = "iOS Launcher v1.0.0 • Nhẹ mượt cho Android 8+"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.ios_text_secondary))
            setPadding(0, dp(20), 0, dp(24))
        }
        content.addView(footer)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(content)
        }
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
    }

    private fun showIconPackPicker() {
        val packs = app.iconPackManager.getAvailableIconPacks()
        val labels = (listOf("Mặc định (Không dùng Icon Pack)") + packs.map { it.label }).toTypedArray()
        val current = app.settingsStore.loadSettings().iconPackPackage
        val selectedIdx = if (current.isEmpty()) 0 else {
            val found = packs.indexOfFirst { it.packageName == current }
            if (found >= 0) found + 1 else 0
        }

        AlertDialog.Builder(this)
            .setTitle("Chọn gói Icon")
            .setSingleChoiceItems(labels, selectedIdx) { dialog, which ->
                val chosenPkg = if (which == 0) "" else packs[which - 1].packageName
                app.settingsStore.saveSettings(
                    app.settingsStore.loadSettings().copy(iconPackPackage = chosenPkg)
                )
                app.iconPackManager.loadPack(chosenPkg)
                app.iconCacheManager.clearCache()
                setResult(RESULT_OK)
                dialog.dismiss()
                renderUI()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun showGridPicker() {
        val options = arrayOf("4 × 5 (Thoáng, máy màn nhỏ)", "4 × 6 (Chuẩn iOS)", "5 × 6 (Nhiều icon hơn)")
        val values = arrayOf(4 to 5, 4 to 6, 5 to 6)
        val settings = app.settingsStore.loadSettings()
        val currentIdx = values.indexOfFirst {
            it.first == settings.gridColumns && it.second == settings.gridRows
        }.coerceAtLeast(1)

        AlertDialog.Builder(this)
            .setTitle("Chọn lưới màn hình chính")
            .setSingleChoiceItems(options, currentIdx) { dialog, which ->
                val (cols, rows) = values[which]
                app.settingsStore.saveSettings(
                    app.settingsStore.loadSettings().copy(gridColumns = cols, gridRows = rows)
                )
                setResult(RESULT_OK)
                dialog.dismiss()
                renderUI()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun createSectionLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 12f
        setTextColor(getColor(R.color.ios_text_secondary))
        setPadding(dp(12), dp(20), dp(12), dp(6))
    }

    private fun createGroup(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.bg_settings_group)
        setPadding(dp(14), dp(4), dp(14), dp(4))
    }

    private fun createDivider(): View = View(this).apply {
        setBackgroundColor(getColor(R.color.ios_divider))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 1
        )
    }

    private fun createActionRow(title: String, subtitle: String, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(12), dp(2), dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        textCol.addView(TextView(this).apply {
            text = title
            textSize = 15.5f
            setTextColor(getColor(R.color.ios_text_primary))
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            textSize = 12.5f
            setTextColor(getColor(R.color.ios_text_secondary))
            setPadding(0, dp(2), 0, 0)
        })
        val chevron = TextView(this).apply {
            text = "›"
            textSize = 22f
            setTextColor(getColor(R.color.ios_text_secondary))
        }
        row.addView(textCol)
        row.addView(chevron)
        return row
    }

    @Suppress("UseSwitchCompatOrMaterialCode")
    private fun createSwitchRow(
        title: String,
        subtitle: String,
        initial: Boolean,
        onToggle: (Boolean) -> Unit
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(10), dp(2), dp(10))
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        textCol.addView(TextView(this).apply {
            text = title
            textSize = 15.5f
            setTextColor(getColor(R.color.ios_text_primary))
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            textSize = 12f
            setTextColor(getColor(R.color.ios_text_secondary))
            setPadding(0, dp(2), 0, 0)
        })
        val sw = Switch(this).apply {
            isChecked = initial
            setOnCheckedChangeListener { _, checked -> onToggle(checked) }
        }
        row.addView(textCol)
        row.addView(sw)
        return row
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
