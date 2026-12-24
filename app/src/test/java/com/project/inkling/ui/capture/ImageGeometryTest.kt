package com.project.inkling.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageGeometryTest {
    @Test
    fun visibleRegion_cropsSidesOfWiderImage() {
        assertEquals(PixelRegion(250, 0, 500, 1000), visibleRegion(1000, 1000, 100, 200))
    }

    @Test
    fun visibleRegion_cropsTopAndBottomOfTallerImage() {
        assertEquals(PixelRegion(0, 250, 1000, 500), visibleRegion(1000, 1000, 200, 100))
    }

    @Test
    fun visibleRegion_withoutViewSize_keepsWholeImage() {
        assertEquals(PixelRegion(0, 0, 640, 480), visibleRegion(640, 480, 0, 0))
    }

    @Test
    fun decodeSize_staysWithinCapOrIsRejected() {
        assertEquals(PixelSize(1000, 800), decodeSize(1000, 800, maxPixels = 5_000_000, minSide = 32))
        assertEquals(PixelSize(2000, 1000), decodeSize(4000, 2000, 2_000_000, 32))
        // 짧은 변을 최소값으로 올리면 상한을 넘는 띠 모양 사진.
        assertNull(decodeSize(1_000_000, 40, 5_000_000, 32))
        assertNull(decodeSize(31, 1000, 5_000_000, 32))
    }

    @Test
    fun photoSource_isOnlyOtherAppsContent() {
        val app = "com.project.inkling"

        assertTrue(isReadablePhotoSource("content", "media", app))
        assertFalse(isReadablePhotoSource("file", null, app))
        assertFalse(isReadablePhotoSource("content", null, app))
        assertFalse(isReadablePhotoSource("content", "$app.sharecards", app))
        assertFalse(isReadablePhotoSource("content", "0@$app.sharecards", app))
    }

    @Test
    fun scaleWithin_limitsTotalPixelsKeepingRatio() {
        assertEquals(1f, scaleWithin(1000, 1000, maxPixels = 2_000_000))
        assertEquals(0.5f, scaleWithin(4000, 2000, maxPixels = 2_000_000))
    }
}
