package com.personal.ioslauncher

import com.personal.ioslauncher.util.SearchNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchNormalizerTest {

    @Test
    fun normalizeStripsVietnameseDiacritics() {
        assertEquals("cai dat", SearchNormalizer.normalize("Cài đặt"))
        assertEquals("dien thoai", SearchNormalizer.normalize("Điện thoại"))
        assertEquals("dong ho", SearchNormalizer.normalize("Đồng hồ"))
        assertEquals("thu vien ung dung", SearchNormalizer.normalize("Thư viện ứng dụng"))
    }

    @Test
    fun matchesAccentInsensitiveAndInitials() {
        assertTrue(SearchNormalizer.matches("Cài đặt", "com.android.settings", "cai dat"))
        assertTrue(SearchNormalizer.matches("Cài đặt", "com.android.settings", "cd"))
        assertTrue(SearchNormalizer.matches("Điện thoại", "com.android.dialer", "dien"))
        assertTrue(SearchNormalizer.matches("Zalo", "com.zing.zalo", "zing"))
        assertFalse(SearchNormalizer.matches("Cài đặt", "com.android.settings", "camera"))
    }
}
