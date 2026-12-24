package com.project.inkling.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverColorTest {
    private val colors = InklingColors()

    @Test
    fun coverColorsFollowFigmaSpec() {
        val inverse = colors.text.inverse
        val primary = colors.text.primary
        val expected = listOf(
            InklingCoverColor(Color(0xFF1F2A44), inverse, hasBorder = false),
            InklingCoverColor(Color(0xFFE7E1D3), primary, hasBorder = true),
            InklingCoverColor(Color(0xFF71332D), inverse, hasBorder = false),
            InklingCoverColor(Color(0xFF44594D), inverse, hasBorder = false),
            InklingCoverColor(Color(0xFFF3F1EC), primary, hasBorder = true),
            InklingCoverColor(Color(0xFFC5B38F), primary, hasBorder = true),
        )

        assertEquals(expected, coverColors())
    }

    @Test
    fun customCoverColor_matchesTheSixCoverColors() {
        coverColors().forEach { cover ->
            assertEquals(cover, inklingCoverColorOf(cover.background))
        }
    }

    @Test
    fun readableContentColor_matchesTheShareCardColors() {
        val cards = with(colors.card) {
            listOf(navy, blue, blueGray, mist, white, paper, ivory, tan, green, red, night)
        }

        cards.forEach { card ->
            assertEquals(card.content, readableContentColorOn(card.background))
        }
    }

    private fun coverColors(): List<InklingCoverColor> = with(colors.cover) {
        listOf(navy, ivory, red, green, gray, tan)
    }
}
