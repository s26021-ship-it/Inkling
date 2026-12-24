package com.project.inkling.ui.format

import androidx.compose.ui.graphics.Color
import com.project.inkling.domain.CoverColor
import com.project.inkling.ui.theme.InklingColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookValueFormatTest {
    @Test
    fun missingCoverColorStaysNull() {
        assertNull((null as CoverColor?).toInklingCoverColor())
    }

    @Test
    fun coverColorUsesThemeCoverColors() {
        val cover = InklingColors().cover

        assertEquals(cover.navy, CoverColor.DEFAULT_MANUAL.toInklingCoverColor())
        assertEquals(cover.ivory, CoverColor(0xE7E1D3).toInklingCoverColor())
    }

    @Test
    fun pickedColorBecomesOpaqueRgb() {
        listOf(0x000000, 0x00010F, 0x3D4F78, 0xFFFFFF).forEach { rgb ->
            val color = Color(0xFF000000 or rgb.toLong())
            assertEquals(CoverColor(rgb), color.toCoverColor())
        }
        assertEquals(CoverColor(0x3D4F78), Color(0x803D4F78).toCoverColor())
    }

    @Test
    fun missingRatingIsZeroStars() {
        assertEquals(0, bookRatingToStars(null))
        assertEquals(9, bookRatingToStars(9))
        assertNull(starsToBookRating(0))
        assertEquals(1, starsToBookRating(1))
        assertEquals(10, starsToBookRating(10))
    }
}
