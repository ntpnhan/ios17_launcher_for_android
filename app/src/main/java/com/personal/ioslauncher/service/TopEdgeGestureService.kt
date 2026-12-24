package com.personal.ioslauncher.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.personal.ioslauncher.R
import com.personal.ioslauncher.ui.controlcenter.ControlCenterOverlayView
import com.personal.ioslauncher.ui.notifications.NotificationCenterOverlayView
import com.personal.ioslauncher.ui.settings.SettingsActivity

/**
 * Optional foreground service that places two thin invisible edge strips at the top
 * of the screen so users can pull down iOS 17 Notification Center (left/center) and
 * Control Center (right) even from inside other apps.
 */
class TopEdgeGestureService : Service() {

    private var windowManager: WindowManager? = null
    private var leftStrip: View? = null
    private var rightStrip: View? = null
    private var activeOverlay: View? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        startForegroundCompat()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        attachEdgeStrips()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        removeActiveOverlay()
        removeStrip(leftStrip)
        removeStrip(rightStrip)
        leftStrip = null
        rightStrip = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Cử chỉ cạnh trên iOS",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Cho phép kéo từ cạnh trên để mở Trung tâm thông báo & điều khiển"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ios_settings)
            .setContentTitle("Cử chỉ cạnh trên iOS đang bật")
            .setContentText("Vuốt xuống góc trên trái/phải để mở thông báo & điều khiển")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun attachEdgeStrips() {
        val wm = windowManager ?: return
        val screenW = resources.displayMetrics.widthPixels
        val stripHeight = dp(18)

        leftStrip = createStrip { openNotificationCenter() }
        val leftParams = WindowManager.LayoutParams(
            (screenW * 0.56f).toInt(),
            stripHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        rightStrip = createStrip { openControlCenter() }
        val rightParams = WindowManager.LayoutParams(
            (screenW * 0.42f).toInt(),
            stripHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
        }

        try {
            wm.addView(leftStrip, leftParams)
            wm.addView(rightStrip, rightParams)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun createStrip(onPullDown: () -> Unit): View {
        val threshold = dp(28).toFloat()
        var startY = 0f
        var triggered = false
        return View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startY = event.rawY
                        triggered = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!triggered && event.rawY - startY > threshold) {
                            triggered = true
                            onPullDown()
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        triggered = false
                        true
                    }
                    else -> false
                }
            }
        }
    }

    private fun openNotificationCenter() {
        removeActiveOverlay()
        val view = NotificationCenterOverlayView(this).apply {
            setPadding(0, dp(24), 0, dp(12))
            onClose = { removeActiveOverlay() }
        }
        showFullScreenOverlay(view)
        view.show()
    }

    private fun openControlCenter() {
        removeActiveOverlay()
        val view = ControlCenterOverlayView(this).apply {
            setPadding(0, dp(24), 0, dp(12))
            onOpenSettings = {
                startActivity(Intent(this@TopEdgeGestureService, SettingsActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
            onClose = { removeActiveOverlay() }
        }
        showFullScreenOverlay(view)
        view.show()
    }

    private fun showFullScreenOverlay(view: View) {
        val wm = windowManager ?: return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        try {
            wm.addView(view, params)
            activeOverlay = view
        } catch (_: Exception) {
        }
    }

    private fun removeActiveOverlay() {
        activeOverlay?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
            activeOverlay = null
        }
    }

    private fun removeStrip(view: View?) {
        if (view != null) {
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val CHANNEL_ID = "ios_top_edge_gesture"
        private const val NOTIFICATION_ID = 4102

        fun sync(context: Context, enabled: Boolean) {
            val intent = Intent(context, TopEdgeGestureService::class.java)
            if (enabled && Settings.canDrawOverlays(context)) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                } catch (_: Exception) {
                }
            } else {
                try {
                    context.stopService(intent)
                } catch (_: Exception) {
                }
            }
        }
    }
}
