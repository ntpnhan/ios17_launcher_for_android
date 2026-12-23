package com.personal.ioslauncher

import com.personal.ioslauncher.icons.SquircleIconProcessor
import org.junit.Assert.assertEquals
import org.junit.Test

class SquircleIconColorTest {

    @Test
    fun picksDominantPerimeterColorForFilledIcon() {
        val blue = 0xFF007AFF.toInt()
        val white = 0xFFFFFFFF.toInt()
        val edges = listOf(blue, blue, blue, blue, blue, white)
        val result = SquircleIconProcessor.computeSmartBackgroundColor(
            edgePixels = edges,
            contentLuminance = 0.4f,
            isFilledShape = true
        )
        assertEquals(blue, result)
    }

    @Test
    fun picksDarkTileForLightTransparentSilhouette() {
        val result = SquircleIconProcessor.computeSmartBackgroundColor(
            edgePixels = emptyList(),
            contentLuminance = 0.9f,
            isFilledShape = false
        )
        assertEquals(0xFF2C2C2E.toInt(), result)
    }

    @Test
    fun picksLightNeutralTileForDarkTransparentSilhouette() {
        val result = SquircleIconProcessor.computeSmartBackgroundColor(
            edgePixels = emptyList(),
            contentLuminance = 0.3f,
            isFilledShape = false
        )
        assertEquals(0xFFF2F2F7.toInt(), result)
    }
}
