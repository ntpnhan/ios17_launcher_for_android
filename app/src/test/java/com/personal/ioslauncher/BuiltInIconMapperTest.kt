package com.personal.ioslauncher

import com.personal.ioslauncher.icons.BuiltInIconMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BuiltInIconMapperTest {

    @Test
    fun mapsCommonSystemAndDynamicApps() {
        assertEquals(
            BuiltInIconMapper.KEY_DYNAMIC_CLOCK,
            BuiltInIconMapper.resolveKey("com.google.android.deskclock", "", "Đồng hồ")
        )
        assertEquals(
            BuiltInIconMapper.KEY_DYNAMIC_CALENDAR,
            BuiltInIconMapper.resolveKey("com.google.android.calendar", "", "Lịch")
        )
        assertEquals(
            BuiltInIconMapper.KEY_PHONE,
            BuiltInIconMapper.resolveKey("com.android.dialer", "", "Điện thoại")
        )
        assertEquals(
            BuiltInIconMapper.KEY_MESSAGES,
            BuiltInIconMapper.resolveKey("com.google.android.apps.messaging", "", "Tin nhắn")
        )
        assertEquals(
            BuiltInIconMapper.KEY_SETTINGS,
            BuiltInIconMapper.resolveKey("com.android.settings", "", "Cài đặt")
        )
        assertEquals(
            BuiltInIconMapper.KEY_BROWSER,
            BuiltInIconMapper.resolveKey("com.android.chrome", "", "Chrome")
        )
        assertNull(BuiltInIconMapper.resolveKey("com.unknown.mycustomapp", "", "MyApp"))
    }
}
