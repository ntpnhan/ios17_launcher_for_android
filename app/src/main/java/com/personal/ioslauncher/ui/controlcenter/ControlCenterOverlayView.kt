package com.personal.ioslauncher.ui.controlcenter

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.personal.ioslauncher.R
import com.personal.ioslauncher.ui.widget.IOSBuiltInWidgetView

class ControlCenterOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var onOpenSettings: (() -> Unit)? = null
    var onClose: (() -> Unit)? = null

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private var torchEnabled = false
    private var torchTileView: TextView? = null
    private var ringerTileView: TextView? = null
    private var batteryTextView: TextView? = null
    private var brightnessSeek: SeekBar? = null
    private var volumeSeek: SeekBar? = null

    init {
        setBackgroundColor(0xD6121214.toInt())
        isClickable = true
        isFocusable = true
        visibility = View.GONE

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(42), dp(20), dp(24))
        }

        // Top status bar: battery + close
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(18))
        }
        batteryTextView = TextView(context).apply {
            text = "Pin 100%"
            textSize = 14f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(context).apply {
            text = "✕ Đóng"
            textSize = 14f
            setTextColor(0xCCFFFFFF.toInt())
            setPadding(dp(12), dp(6), dp(8), dp(6))
            setOnClickListener { hide() }
        }
        topRow.addView(batteryTextView)
        topRow.addView(closeBtn)
        container.addView(topRow)

        // Row 1: Connectivity 2x2 + Media Controls
        val row1 = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        // Connectivity card
        val connCard = GridLayout(context).apply {
            columnCount = 2
            rowCount = 2
            setBackgroundResource(R.drawable.bg_cc_card)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, dp(148), 1f).apply {
                marginEnd = dp(12)
            }
        }
        connCard.addView(createConnBtn("✈", "Máy bay", Color.parseColor("#FF9500")) {
            openSafe(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
        })
        connCard.addView(createConnBtn("📶", "Dữ liệu", Color.parseColor("#34C759")) {
            openInternetPanel()
        })
        connCard.addView(createConnBtn("Wi‑Fi", "Wi‑Fi", Color.parseColor("#007AFF")) {
            openInternetPanel()
        })
        connCard.addView(createConnBtn("ᛒ", "BT", Color.parseColor("#0A84FF")) {
            openSafe(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        })
        row1.addView(connCard)

        // Media card
        val mediaCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_cc_card)
            setPadding(dp(12), dp(14), dp(12), dp(14))
            layoutParams = LinearLayout.LayoutParams(0, dp(148), 1f)
        }
        mediaCard.addView(TextView(context).apply {
            text = "Đang phát"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        mediaCard.addView(TextView(context).apply {
            text = "Điều khiển nhạc"
            textSize = 11.5f
            setTextColor(0xAAFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(14))
        })
        val mediaBtns = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        mediaBtns.addView(createMediaBtn("⏮") { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
        mediaBtns.addView(createMediaBtn("⏯") { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) })
        mediaBtns.addView(createMediaBtn("⏭") { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) })
        mediaCard.addView(mediaBtns)
        row1.addView(mediaCard)

        container.addView(row1)

        // Row 2: Brightness & Volume sliders
        val slidersCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_cc_card)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        slidersCard.addView(TextView(context).apply {
            text = "☀  Độ sáng màn hình"
            textSize = 12.5f
            setTextColor(0xDDFFFFFF.toInt())
            setPadding(0, 0, 0, dp(4))
        })
        brightnessSeek = SeekBar(context).apply {
            max = 100
            progress = 60
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) applyBrightness(progress)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        slidersCard.addView(brightnessSeek)

        slidersCard.addView(TextView(context).apply {
            text = "🔊  Âm lượng đa phương tiện"
            textSize = 12.5f
            setTextColor(0xDDFFFFFF.toInt())
            setPadding(0, dp(12), 0, dp(4))
        })
        volumeSeek = SeekBar(context).apply {
            max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            progress = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0)
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        slidersCard.addView(volumeSeek)
        container.addView(slidersCard)

        // Row 3: Quick action tiles
        val tilesGrid = GridLayout(context).apply {
            columnCount = 3
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            )
        }
        val tileW = ((resources.displayMetrics.widthPixels - dp(64)) / 3).coerceAtLeast(dp(86))

        torchTileView = createTile("🔦\nĐèn pin", tileW) { toggleFlashlight() }
        tilesGrid.addView(torchTileView)

        ringerTileView = createTile("🔔\nChuông", tileW) { cycleRingerMode() }
        tilesGrid.addView(ringerTileView)

        tilesGrid.addView(createTile("📷\nMáy ảnh", tileW) {
            hide()
            openSafe(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        })
        tilesGrid.addView(createTile("🧮\nMáy tính", tileW) {
            hide()
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
            openSafe(intent)
        })
        tilesGrid.addView(createTile("🖼\nHình nền", tileW) {
            hide()
            openSafe(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Chọn hình nền"))
        })
        tilesGrid.addView(createTile("⚙\nCài đặt", tileW) {
            hide()
            onOpenSettings?.invoke()
        })

        container.addView(tilesGrid)
        scroll.addView(container)
        addView(scroll)

        // Tap empty area to close
        container.setOnClickListener { hide() }
    }

    fun show() {
        refreshState()
        visibility = View.VISIBLE
        alpha = 0f
        translationY = -dp(40).toFloat()
        animate().alpha(1f).translationY(0f).setDuration(180).start()
    }

    fun hide() {
        animate().alpha(0f).translationY(-dp(24).toFloat()).setDuration(140).withEndAction {
            visibility = View.GONE
            onClose?.invoke()
        }.start()
    }

    fun isShowing(): Boolean = visibility == View.VISIBLE

    private fun refreshState() {
        val (pct, charging) = IOSBuiltInWidgetView.getBatteryStatus(context)
        batteryTextView?.text = if (charging) "⚡ Pin $pct% (Đang sạc)" else "Pin $pct%"

        volumeSeek?.apply {
            max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            progress = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        }
        updateRingerLabel()
        updateTorchVisual()
        try {
            val cur = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            brightnessSeek?.progress = (cur * 100 / 255).coerceIn(1, 100)
        } catch (_: Exception) {
        }
    }

    private fun applyBrightness(percent: Int) {
        val level = (percent * 255 / 100).coerceIn(10, 255)
        // Always update current window brightness immediately for responsive feedback
        (context as? Activity)?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = (percent / 100f).coerceIn(0.05f, 1f)
            win.attributes = lp
        }
        if (Settings.System.canWrite(context)) {
            try {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, level)
            } catch (_: Exception) {
            }
        }
    }

    private fun toggleFlashlight() {
        val cm = cameraManager ?: return
        try {
            val camId = cm.cameraIdList.firstOrNull() ?: return
            torchEnabled = !torchEnabled
            cm.setTorchMode(camId, torchEnabled)
            updateTorchVisual()
        } catch (_: Exception) {
            torchEnabled = false
            updateTorchVisual()
            Toast.makeText(context, "Không bật được đèn pin", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateTorchVisual() {
        torchTileView?.apply {
            setBackgroundResource(if (torchEnabled) R.drawable.bg_cc_tile_active else R.drawable.bg_cc_tile)
            setTextColor(if (torchEnabled) Color.parseColor("#007AFF") else Color.WHITE)
            text = if (torchEnabled) "🔦\nĐang bật" else "🔦\nĐèn pin"
        }
    }

    private fun cycleRingerMode() {
        try {
            val next = when (audioManager.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            audioManager.ringerMode = next
            updateRingerLabel()
        } catch (_: Exception) {
            Toast.makeText(context, "Cần tắt Không làm phiền để đổi chế độ âm thanh", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateRingerLabel() {
        val label = when (audioManager.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> "📳\nRung"
            AudioManager.RINGER_MODE_SILENT -> "🔕\nIm lặng"
            else -> "🔔\nChuông"
        }
        ringerTileView?.text = label
    }

    private fun dispatchMediaKey(keyCode: Int) {
        try {
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        } catch (_: Exception) {
        }
    }

    private fun openInternetPanel() {
        hide()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            openSafe(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        } else {
            openSafe(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
    }

    private fun openSafe(intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Không tìm thấy ứng dụng tương ứng", Toast.LENGTH_SHORT).show()
        }
    }

    private fun createConnBtn(icon: String, desc: String, color: Int, onClick: () -> Unit): View {
        return TextView(context).apply {
            text = icon
            contentDescription = desc
            textSize = if (icon.length > 2) 11f else 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(color)
            }
            layoutParams = GridLayout.LayoutParams().apply {
                width = dp(52)
                height = dp(52)
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun createMediaBtn(symbol: String, onClick: () -> Unit): View {
        return TextView(context).apply {
            text = symbol
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { onClick() }
        }
    }

    private fun createTile(text: String, widthPx: Int, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = 13f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_cc_tile)
            setPadding(dp(6), dp(12), dp(6), dp(12))
            layoutParams = GridLayout.LayoutParams().apply {
                width = widthPx
                height = dp(78)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            setOnClickListener { onClick() }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    private fun checkBt(): Boolean {
        return try {
            @Suppress("DEPRECATION")
            BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
        } catch (_: Exception) {
            false
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
