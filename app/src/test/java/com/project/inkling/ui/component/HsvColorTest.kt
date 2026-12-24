package com.project.inkling.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HsvColorTest {
    @Test
    fun colorSurvivesRoundTrip() {
        val channels = listOf(0, 1, 61, 79, 120, 128, 254, 255)
        channels.forEach { red ->
            channels.forEach { green ->
                channels.forEach { blue ->
                    val color = Color(red, green, blue)
                    assertEquals(color, color.toHsv().toColor())
                }
            }
        }
    }

    @Test
    fun primaryHuesAreSixtyDegreesApart() {
        val hues = listOf(
            Color.Red,
            Color.Yellow,
            Color.Green,
            Color.Cyan,
            Color.Blue,
            Color.Magenta,
        ).map { it.toHsv().hue }

        assertEquals(listOf(0f, 60f, 120f, 180f, 240f, 300f), hues)
        assertEquals(Color.Red, HsvColor(FULL_HUE, 1f, 1f).toColor())
    }

    @Test
    fun colorsWithoutHueKeepTheFallback() {
        val fallback = HsvColor(hue = 222f, saturation = 0.5f, value = 0.5f)

        assertEquals(HsvColor(222f, 0f, 1f), Color.White.toHsv(fallback))
        assertEquals(HsvColor(222f, 0.5f, 0f), Color.Black.toHsv(fallback))
    }

    @Test
    fun hexCodeIsUppercaseWithLeadingZeros() {
        assertEquals("#3D4F78", Color(0xFF3D4F78).toHexCode())
        assertEquals("#00010F", Color(0xFF00010F).toHexCode())
    }

    @Test
    fun hexCodeAcceptsOnlySixDigits() {
        val color = Color(0xFF3D4F78)
        listOf("#3D4F78", "3D4F78", "#3d4f78", " #3D4F78 ").forEach { code ->
            assertEquals(code, color, parseHexCode(code))
        }
        listOf("", "#", "#3D4", "#3D4F7", "#3D4F788", "#3D4F7G", "##3D4F7", "+3D4F7").forEach {
            assertNull(it, parseHexCode(it))
        }
    }

    @Test
    fun handlePositionsFollowFigma() {
        val hsv = Color(0xFF3D4F78).toHsv()

        assertEquals(159.5f, handleStart(hsv.saturation, 350.dp).value, 1f)
        assertEquals(72.8f, handleStart(1f - hsv.value, 160.dp).value, 1f)
        assertEquals(203.95f, handleStart(hsv.hue / FULL_HUE, 350.dp).value, 1f)
    }

    @Test
    fun handleStaysInsideAtBothEnds() {
        assertEquals(0.dp, handleStart(0f, 350.dp))
        assertEquals(326.dp, handleStart(1f, 350.dp))
    }
}
