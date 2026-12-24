package com.project.inkling.ui.component

import androidx.compose.ui.graphics.Color
import com.project.inkling.ui.theme.InklingColors
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareCardColorsTest {
    private val colors = InklingColors()
    private val text = colors.text

    @Test
    fun paletteBackgroundsFollowFigmaSpec() = with(colors.card) {
        listOf(paper, white, mist, ivory).forEach { card ->
            assertColors(card.background, text.primary, text.disabled, text.secondary)
        }
        listOf(blueGray, tan).forEach { card ->
            assertColors(card.background, text.primary, text.primary, text.primary)
        }
        listOf(blue, green, red).forEach { card ->
            assertColors(card.background, text.inverse, text.inverse, text.inverse)
        }
        listOf(navy, night).forEach { card ->
            assertColors(card.background, text.inverse, text.inverse, text.inverseSecondary)
        }
    }

    @Test
    fun customBackgroundUsesOneReadableColor() {
        assertColors(Color(0xFFFFE08A), text.primary, text.primary, text.primary)
        assertColors(Color(0xFF402060), text.inverse, text.inverse, text.inverse)
    }

    private fun assertColors(background: Color, content: Color, accent: Color, source: Color) =
        assertEquals(
            ShareCardColors(content, accent, source),
            shareCardColorsOn(background, colors),
        )
}
