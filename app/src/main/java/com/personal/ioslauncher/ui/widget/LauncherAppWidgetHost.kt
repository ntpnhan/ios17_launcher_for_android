package com.personal.ioslauncher.ui.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration

class LauncherAppWidgetHost(context: Context, hostId: Int = HOST_ID) :
    AppWidgetHost(context, hostId) {

    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?
    ): AppWidgetHostView {
        return LauncherAppWidgetHostView(context)
    }

    companion object {
        const val HOST_ID = 1024
    }
}

class LauncherAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    private var hasLongPressed = false
    private var downX = 0f
    private var downY = 0f
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var longPressRunnable: Runnable? = null
    var onWidgetLongPress: (() -> Unit)? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        val listener = onWidgetLongPress ?: return super.onInterceptTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                hasLongPressed = false
                downX = ev.x
                downY = ev.y
                longPressRunnable = Runnable {
                    hasLongPressed = true
                    listener.invoke()
                }.also {
                    postDelayed(it, ViewConfiguration.getLongPressTimeout().toLong())
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (kotlin.math.abs(ev.x - downX) > touchSlop ||
                    kotlin.math.abs(ev.y - downY) > touchSlop
                ) {
                    cancelPending()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cancelPending()
            }
        }
        return hasLongPressed || super.onInterceptTouchEvent(ev)
    }

    private fun cancelPending() {
        longPressRunnable?.let { removeCallbacks(it) }
        longPressRunnable = null
    }
}
