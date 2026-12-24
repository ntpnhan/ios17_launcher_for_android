package com.personal.ioslauncher.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class LauncherNotificationService : NotificationListenerService() {

    data class NotificationItem(
        val key: String,
        val packageName: String,
        val appName: String,
        val title: String,
        val text: String,
        val postTime: Long,
        val isClearable: Boolean,
        val contentIntent: PendingIntent?
    )

    data class MediaInfo(
        val title: String,
        val artist: String,
        val packageName: String
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        rebuildState()
    }

    override fun onListenerDisconnected() {
        instance = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        instance = this
        rebuildState()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        rebuildState()
    }

    private fun rebuildState() {
        val active = try {
            activeNotifications ?: return
        } catch (_: Exception) {
            return
        }
        val pm = packageManager
        val nextCounts = HashMap<String, Int>()
        val nextItems = ArrayList<NotificationItem>(active.size)
        var foundMedia: MediaInfo? = null

        for (sbn in active) {
            val n = sbn.notification ?: continue
            val pkg = sbn.packageName ?: continue
            val extras = n.extras

            // Skip group summary duplicates
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue

            // Detect active media notification for Control Center "Now Playing"
            val isMedia = n.category == Notification.CATEGORY_TRANSPORT ||
                (extras != null && extras.containsKey(Notification.EXTRA_MEDIA_SESSION))
            if (isMedia && foundMedia == null) {
                val mediaTitle = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val mediaArtist = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                if (mediaTitle.isNotEmpty() || mediaArtist.isNotEmpty()) {
                    foundMedia = MediaInfo(
                        title = mediaTitle.ifEmpty { "Đang phát nhạc" },
                        artist = mediaArtist,
                        packageName = pkg
                    )
                }
            }

            // Skip our own persistent top-edge foreground service notification
            if (pkg == packageName && (n.flags and Notification.FLAG_ONGOING_EVENT) != 0) continue

            // Badge count ignores ongoing/persistent notifications
            if ((n.flags and Notification.FLAG_ONGOING_EVENT) == 0) {
                nextCounts[pkg] = (nextCounts[pkg] ?: 0) + 1
            }

            // Notification Center list shows non-media, clearable or informative notifications
            if (isMedia) continue
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
            val normalText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val body = bigText.ifEmpty { normalText }
            if (title.isEmpty() && body.isEmpty()) continue

            val appName = try {
                val ai = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(ai)?.toString()?.ifBlank { pkg } ?: pkg
            } catch (_: Exception) {
                pkg
            }

            nextItems.add(
                NotificationItem(
                    key = sbn.key,
                    packageName = pkg,
                    appName = appName,
                    title = title.ifEmpty { appName },
                    text = body,
                    postTime = sbn.postTime,
                    isClearable = sbn.isClearable,
                    contentIntent = n.contentIntent
                )
            )
        }

        nextItems.sortByDescending { it.postTime }

        counts.clear()
        counts.putAll(nextCounts)
        activeList.clear()
        activeList.addAll(nextItems)
        currentMedia = foundMedia

        onBadgesChanged?.invoke()
        onNotificationsChanged?.invoke()
    }

    companion object {
        @Volatile
        private var instance: LauncherNotificationService? = null

        private val counts = ConcurrentHashMap<String, Int>()
        private val activeList = CopyOnWriteArrayList<NotificationItem>()

        @Volatile
        var currentMedia: MediaInfo? = null
            private set

        @Volatile
        var onBadgesChanged: (() -> Unit)? = null

        @Volatile
        var onNotificationsChanged: (() -> Unit)? = null

        fun getCount(packageName: String): Int = counts[packageName] ?: 0

        fun getActiveNotifications(): List<NotificationItem> = activeList.toList()

        fun dismissNotification(key: String) {
            try {
                instance?.cancelNotification(key)
            } catch (_: Exception) {
            }
        }

        fun clearAllNotifications() {
            try {
                instance?.cancelAllNotifications()
            } catch (_: Exception) {
            }
        }

        fun requestRefresh() {
            try {
                instance?.rebuildState()
            } catch (_: Exception) {
            }
        }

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
