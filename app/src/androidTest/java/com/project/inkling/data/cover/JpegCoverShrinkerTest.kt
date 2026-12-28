package com.project.inkling.data.cover

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JpegCoverShrinkerTest {
    private val shrinker = JpegCoverShrinker()

    private fun image(
        width: Int,
        height: Int,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
        color: Int = Color.BLUE,
    ): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return ByteArrayOutputStream().also { bitmap.compress(format, 90, it) }.toByteArray()
    }

    private fun decode(image: ByteArray) = BitmapFactory.decodeByteArray(image, 0, image.size)

    @Test
    fun largeCover_isShrunkKeepingItsRatio_andSmallCoverKeepsItsSize() {
        val large = decode(shrinker.shrink(image(1200, 1500, Bitmap.CompressFormat.JPEG))!!)
        assertEquals(600 to 750, large.width to large.height)

        val small = decode(shrinker.shrink(image(100, 150))!!)
        assertEquals(100 to 150, small.width to small.height)
    }

    @Test
    fun transparentCover_getsAWhiteBackground() {
        val pixel = decode(shrinker.shrink(image(100, 150, color = Color.TRANSPARENT))!!)
            .getPixel(50, 50)

        assertTrue(Color.red(pixel) > 250 && Color.green(pixel) > 250 && Color.blue(pixel) > 250)
    }

    @Test
    fun imageWithTooManyPixels_isRejected() {
        val smallLimit = JpegCoverShrinker(maxPixels = 100L * 150)

        assertNotNull(smallLimit.shrink(image(100, 150)))
        assertNull(smallLimit.shrink(image(101, 150)))
    }

    @Test
    fun brokenOrTinyImage_isRejected() {
        assertNull(shrinker.shrink("<html>없음</html>".toByteArray()))
        assertNull(shrinker.shrink(image(1, 1)))
        assertNull(shrinker.shrink(image(400, 600).copyOf(20)))
        assertNull(shrinker.shrink(ByteArray(0)))
    }
}
