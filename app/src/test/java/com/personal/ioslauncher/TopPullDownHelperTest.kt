package com.personal.ioslauncher

import com.personal.ioslauncher.util.PullDownTarget
import com.personal.ioslauncher.util.TopPullDownHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class TopPullDownHelperTest {

    @Test
    fun classifiesTopLeftCenterRightAndMiddleZones() {
        val w = 720
        val h = 1600

        // Top-left -> Notification Center
        assertEquals(
            PullDownTarget.NOTIFICATION_CENTER,
            TopPullDownHelper.classifyPullDown(100f, 80f, w, h)
        )
        // Top-center -> Notification Center
        assertEquals(
            PullDownTarget.NOTIFICATION_CENTER,
            TopPullDownHelper.classifyPullDown(360f, 200f, w, h)
        )
        // Top-right -> Control Center
        assertEquals(
            PullDownTarget.CONTROL_CENTER,
            TopPullDownHelper.classifyPullDown(520f, 120f, w, h)
        )
        // Middle of home screen -> Spotlight
        assertEquals(
            PullDownTarget.SPOTLIGHT,
            TopPullDownHelper.classifyPullDown(360f, 700f, w, h)
        )
        assertEquals(
            PullDownTarget.SPOTLIGHT,
            TopPullDownHelper.classifyPullDown(650f, 800f, w, h)
        )
    }

    @Test
    fun formatsRelativeTimeInVietnamese() {
        val now = 1_000_000_000L
        assertEquals("bây giờ", TopPullDownHelper.formatRelativeTime(now - 20_000L, now))
        assertEquals("5p", TopPullDownHelper.formatRelativeTime(now - 5 * 60_000L, now))
        assertEquals("3g", TopPullDownHelper.formatRelativeTime(now - 3 * 3_600_000L, now))
        assertEquals("2 ngày", TopPullDownHelper.formatRelativeTime(now - 2 * 86_400_000L, now))
    }
}
