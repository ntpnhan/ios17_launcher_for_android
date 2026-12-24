package com.personal.ioslauncher.util

enum class PullDownTarget {
    NOTIFICATION_CENTER,
    CONTROL_CENTER,
    SPOTLIGHT
}

object TopPullDownHelper {

    fun classifyPullDown(
        startX: Float,
        startY: Float,
        screenWidth: Int,
        screenHeight: Int
    ): PullDownTarget {
        if (screenWidth <= 0 || screenHeight <= 0) return PullDownTarget.SPOTLIGHT
        return if (startY <= screenHeight * 0.24f) {
            if (startX >= screenWidth * 0.58f) {
                PullDownTarget.CONTROL_CENTER
            } else {
                PullDownTarget.NOTIFICATION_CENTER
            }
        } else {
            PullDownTarget.SPOTLIGHT
        }
    }

    fun formatRelativeTime(postTimeMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffMs = (nowMs - postTimeMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        return when {
            minutes < 1L -> "bây giờ"
            minutes < 60L -> "${minutes}p"
            minutes < 24L * 60L -> "${minutes / 60L}g"
            else -> "${minutes / (24L * 60L)} ngày"
        }
    }
}
