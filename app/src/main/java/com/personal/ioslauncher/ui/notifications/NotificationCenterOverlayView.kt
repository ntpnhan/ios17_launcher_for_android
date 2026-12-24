package com.personal.ioslauncher.ui.notifications

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.camera2.CameraManager
import android.provider.MediaStore
import android.provider.Settings
import android.text.TextUtils
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.personal.ioslauncher.R
import com.personal.ioslauncher.service.LauncherNotificationService
import com.personal.ioslauncher.ui.widget.IOSBuiltInWidgetView
import com.personal.ioslauncher.util.TopPullDownHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Authentic iOS 17 Notification Center (Cover Sheet) pulled down from top-left / top-center.
 */
class NotificationCenterOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var onClose: (() -> Unit)? = null

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private var torchEnabled = false

    private val dateText: TextView
    private val clockText: TextView
    private val clearAllBtn: TextView
    private val listContainer: LinearLayout
    private val torchBtn: TextView

    private val swipeDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            if (e1 == null) return false
            val dy = e2.y - e1.y
            val dx = e2.x - e1.x
            if (dy < -dp(60) && abs(dy) > abs(dx) * 1.4f && velocityY < -300f) {
                hide()
                return true
            }
            return false
        }
    })

    init {
        setBackgroundColor(0xD40C0C0E.toInt())
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = true
        visibility = View.GONE

        val rootCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        // Top iOS 17 lock-style Date + Large Clock
        val clockHeader = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(26), dp(20), dp(14))
        }
        dateText = TextView(context).apply {
            textSize = 18f
            setTextColor(0xE6FFFFFF.toInt())
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 0f, 1f, 0x66000000)
        }
        clockText = TextView(context).apply {
            textSize = 68f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            setShadowLayer(8f, 0f, 2f, 0x66000000)
        }
        clockHeader.addView(dateText)
        clockHeader.addView(clockText)
        rootCol.addView(clockHeader)

        // Section header row: "Trung tâm thông báo" + "Xóa tất cả"
        val sectionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(10))
        }
        sectionRow.addView(TextView(context).apply {
            text = "Trung tâm thông báo"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        })
        clearAllBtn = TextView(context).apply {
            text = "Xóa tất cả"
            textSize = 12.5f
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_search_pill_dark)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener {
                LauncherNotificationService.clearAllNotifications()
                postDelayed({ refreshContent() }, 200)
            }
        }
        sectionRow.addView(clearAllBtn)
        rootCol.addView(sectionRow)

        // Notifications scroll list
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(16))
        }
        scroll.addView(listContainer)
        rootCol.addView(scroll)

        // Bottom Cover Sheet row: Flashlight circle | Home bar | Camera circle
        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(34), dp(10), dp(34), dp(18))
        }
        torchBtn = TextView(context).apply {
            text = "🔦"
            textSize = 20f
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_cover_circle_btn)
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
            setOnClickListener { toggleFlashlight() }
        }
        val homeBarWrap = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            setOnClickListener { hide() }
        }
        homeBarWrap.addView(View(context).apply {
            setBackgroundResource(R.drawable.bg_home_bar)
            layoutParams = LayoutParams(dp(120), dp(5), Gravity.CENTER)
        })
        val cameraBtn = TextView(context).apply {
            text = "📷"
            textSize = 20f
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_cover_circle_btn)
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
            setOnClickListener {
                hide()
                openSafe(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            }
        }
        bottomRow.addView(torchBtn)
        bottomRow.addView(homeBarWrap)
        bottomRow.addView(cameraBtn)
        rootCol.addView(bottomRow)

        addView(rootCol)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        swipeDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP && isShowing()) {
            hide()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    fun show() {
        refreshContent()
        visibility = View.VISIBLE
        alpha = 0f
        translationY = -dp(48).toFloat()
        animate().alpha(1f).translationY(0f).setDuration(190).start()
        requestFocus()
    }

    fun hide() {
        animate().alpha(0f).translationY(-dp(36).toFloat()).setDuration(150).withEndAction {
            visibility = View.GONE
            translationY = 0f
            onClose?.invoke()
        }.start()
    }

    fun beginInteractivePull() {
        refreshContent()
        animate().cancel()
        visibility = View.VISIBLE
        alpha = 0f
        val h = (height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels).toFloat()
        translationY = -h * 0.25f
    }

    fun updateInteractivePull(fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        val h = (height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels).toFloat()
        alpha = f
        translationY = -h * 0.25f * (1f - f)
    }

    fun settleInteractivePull(open: Boolean) {
        if (open) {
            animate().alpha(1f).translationY(0f).setDuration(180).withEndAction {
                requestFocus()
            }.start()
        } else {
            hide()
        }
    }

    fun isShowing(): Boolean = visibility == View.VISIBLE

    fun refreshContent() {
        val cal = Calendar.getInstance()
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(cal.time)
        val dateStr = "${IOSBuiltInWidgetView.vietnameseDayOfWeek(cal)}, ${cal.get(Calendar.DAY_OF_MONTH)} tháng ${cal.get(Calendar.MONTH) + 1}"
        dateText.text = dateStr
        clockText.text = timeStr
        updateTorchVisual()

        listContainer.removeAllViews()
        val hasPermission = LauncherNotificationService.isPermissionGranted(context)
        if (!hasPermission) {
            clearAllBtn.visibility = View.GONE
            listContainer.addView(buildPermissionCard())
            return
        }

        val items = LauncherNotificationService.getActiveNotifications()
        clearAllBtn.visibility = if (items.any { it.isClearable }) View.VISIBLE else View.GONE

        if (items.isEmpty()) {
            listContainer.addView(buildEmptyState())
            return
        }

        val pm = context.packageManager
        val now = System.currentTimeMillis()
        for (item in items) {
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_notif_card)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    hide()
                    try {
                        if (item.contentIntent != null) {
                            item.contentIntent.send()
                        } else {
                            pm.getLaunchIntentForPackage(item.packageName)?.let {
                                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(it)
                            }
                        }
                    } catch (_: Exception) {
                        pm.getLaunchIntentForPackage(item.packageName)?.let {
                            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(it)
                        }
                    }
                }
            }

            val iconView = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                    marginEnd = dp(10)
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                val drawable = try {
                    pm.getApplicationIcon(item.packageName)
                } catch (_: Exception) {
                    null
                }
                setImageDrawable(drawable)
            }
            card.addView(iconView)

            val textCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val titleRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            titleRow.addView(TextView(context).apply {
                text = item.title
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            titleRow.addView(TextView(context).apply {
                text = TopPullDownHelper.formatRelativeTime(item.postTime, now)
                textSize = 11.5f
                setTextColor(0x99FFFFFF.toInt())
                setPadding(dp(6), 0, 0, 0)
            })
            textCol.addView(titleRow)

            if (item.text.isNotEmpty()) {
                textCol.addView(TextView(context).apply {
                    text = item.text
                    textSize = 13f
                    setTextColor(0xDDFFFFFF.toInt())
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, 0)
                })
            }
            card.addView(textCol)

            if (item.isClearable) {
                card.addView(TextView(context).apply {
                    text = "✕"
                    textSize = 13f
                    setTextColor(0x99FFFFFF.toInt())
                    setPadding(dp(10), dp(6), dp(4), dp(6))
                    setOnClickListener {
                        LauncherNotificationService.dismissNotification(item.key)
                        postDelayed({ refreshContent() }, 150)
                    }
                })
            }

            listContainer.addView(card)
        }
    }

    private fun buildPermissionCard(): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundResource(R.drawable.bg_notif_card)
            setPadding(dp(20), dp(20), dp(20), dp(20))

            addView(TextView(context).apply {
                text = "Bật quyền đọc thông báo"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })
            addView(TextView(context).apply {
                text = "Để hiển thị thông báo trực tiếp kiểu iOS 17 và chấm đỏ (Badges) trên icon."
                textSize = 13f
                setTextColor(0xCCFFFFFF.toInt())
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(14))
            })
            addView(TextView(context).apply {
                text = "Cấp quyền ngay"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#007AFF"))
                setPadding(dp(18), dp(9), dp(18), dp(9))
                setOnClickListener {
                    hide()
                    openSafe(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            })
        }
    }

    private fun buildEmptyState(): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(40), dp(20), dp(20))

            addView(TextView(context).apply {
                text = "Không có thông báo mới"
                textSize = 15f
                setTextColor(0xB3FFFFFF.toInt())
                gravity = Gravity.CENTER
            })
            addView(TextView(context).apply {
                text = "Mở thanh thông báo Android"
                textSize = 13f
                setTextColor(0xFF0A84FF.toInt())
                setPadding(dp(12), dp(12), dp(12), dp(8))
                setOnClickListener {
                    hide()
                    expandSystemStatusBar()
                }
            })
        }
    }

    @SuppressLint("WrongConstant")
    private fun expandSystemStatusBar() {
        try {
            val sbService = context.getSystemService("statusbar")
            val sbManager = Class.forName("android.app.StatusBarManager")
            sbManager.getMethod("expandNotificationsPanel").invoke(sbService)
        } catch (_: Exception) {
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
        torchBtn.setBackgroundResource(
            if (torchEnabled) R.drawable.bg_cover_circle_btn_active else R.drawable.bg_cover_circle_btn
        )
    }

    private fun openSafe(intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Không mở được ứng dụng tương ứng", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
