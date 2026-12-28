package com.project.inkling.ui.format

import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.theme.inklingTypography
import com.project.inkling.ui.theme.withQuoteTypeface
import org.junit.Assert.assertEquals
import org.junit.Test

class QuoteFontFormatTest {
    // 이미 저장한 기기가 있으므로 바꾸면 안 되는 값이다.
    @Test
    fun ids_stayTheSame() {
        assertEquals(
            listOf(
                "noto_serif",
                "noto_sans",
                "nanum_myeongjo",
                "gowun_batang",
                "gowun_dodum",
                "nanum_pen",
            ),
            QuoteFont.entries.map { it.id },
        )
    }

    @Test
    fun defaultFont_keepsTypographyAsIs() {
        val typeface = QuoteFont.DEFAULT.toInklingQuoteTypeface()

        assertEquals(inklingTypography, inklingTypography.withQuoteTypeface(typeface))
    }

    @Test
    fun everyFont_hasItsOwnFamily() {
        val fontFamilies = QuoteFont.entries.map { it.toInklingQuoteTypeface().fontFamily }

        assertEquals(fontFamilies.size, fontFamilies.distinct().size)
    }
}
