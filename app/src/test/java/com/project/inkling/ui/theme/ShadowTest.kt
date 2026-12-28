package com.project.inkling.ui.theme

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ShadowTest {
    private val shadows = InklingShadows()

    @Test
    fun cardShadowIsFaintAndClose() {
        with(shadows.card) {
            assertEquals(DpOffset(x = 0.dp, y = 2.dp), offset)
            assertEquals(8.dp, radius)
            assertEquals(0.dp, spread)
            assertEquals(Navy900.copy(alpha = 0.06f), color)
        }
    }

    @Test
    fun floatingShadowFollowsFigmaSpec() {
        with(shadows.floating) {
            assertEquals(DpOffset(x = 0.dp, y = 4.dp), offset)
            assertEquals(16.dp, radius)
            assertEquals(0.dp, spread)
            assertEquals(Navy900.copy(alpha = 0.16f), color)
        }
    }

    @Test
    fun sheetShadowFollowsFigmaSpec() {
        with(shadows.sheet) {
            assertEquals(DpOffset(x = 0.dp, y = (-4).dp), offset)
            assertEquals(24.dp, radius)
            assertEquals(0.dp, spread)
            assertEquals(Navy900.copy(alpha = 0.12f), color)
        }
    }
}
