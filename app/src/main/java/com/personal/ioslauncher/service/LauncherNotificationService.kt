package com.personal.ioslauncher.service

import android.app.Notification
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

class LauncherNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        rebuildCounts()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        rebuildCounts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        rebuildCounts()
    }

    private fun rebuildCounts() {
        val active = try {
            activeNotifications ?: return
        } catch (_: Exception) {
            return
        }
        val next = HashMap<String, Int>()
        for (sbn in active) {
            val n = sbn.notification ?: continue
            // Skip persistent/ongoing system notifications (e.g., music player, foreground services)
            if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
            val pkg = sbn.packageName ?: continue
            next[pkg] = (next[pkg] ?: 0) + 1
        }
        counts.clear()
        counts.putAll(next)
        onBadgesChanged?.invoke()
    }

    companion object {
        private val counts = ConcurrentHashMap<String, Int>()

        @Volatile
        var onBadgesChanged: (() -> Unit)? = null

        fun getCount(packageName: String): Int = counts[packageName] ?: 0

        fun isPermissionGranted(context: Context): Boolean {
            return try {
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners"
                ) ?: return false
                enabled.contains(context.packageName)
            } catch (_: Exception) {
                false
            }
        }
    }
}
