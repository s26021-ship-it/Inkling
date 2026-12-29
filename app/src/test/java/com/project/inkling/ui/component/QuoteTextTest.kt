package com.project.inkling.ui.component

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.em
import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.format.toInklingQuoteTypeface
import com.project.inkling.ui.theme.NANUM_PEN_SIZE_SCALE
import com.project.inkling.ui.theme.NotoSerifKrFontFamily
import com.project.inkling.ui.theme.inklingTypography
import com.project.inkling.ui.theme.withQuoteTypeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QuoteTextTest {
    @Test
    fun otherFonts_keepTextWithoutStyles() {
        (QuoteFont.entries - QuoteFont.NANUM_PEN).forEach { font ->
            val style = quoteStyle(font)

            assertEquals(font.id, AnnotatedString(MARKED_QUOTE), quoteText(MARKED_QUOTE, style))
            assertNull(font.id, quoteOutputTransformation(style))
        }
    }

    @Test
    fun pen_drawsMissingMarksInSerifAtOriginalSize() {
        val text = quoteText(MARKED_QUOTE, quoteStyle(QuoteFont.NANUM_PEN))

        assertEquals(MARKED_QUOTE, text.text)
        assertEquals(
            listOf("『", "』", "「", "」…", "——"),
            text.spanStyles.map { MARKED_QUOTE.substring(it.start, it.end) },
        )
        text.spanStyles.forEach { span ->
            assertEquals(NotoSerifKrFontFamily, span.item.fontFamily)
            assertEquals((1 / NANUM_PEN_SIZE_SCALE).em, span.item.fontSize)
        }
        assertNotNull(quoteOutputTransformation(quoteStyle(QuoteFont.NANUM_PEN)))
    }

    @Test
    fun pen_findsEveryMissingMark() {
        val missing = "『』「」…—–―·•‥※〈〉《》【】〔〕、。・〜′″←↑→↓○●□★☆♡♥√"

        assertEquals(listOf(missing.indices), missingPenMarkRanges(missing))
    }

    @Test
    fun pen_keepsItsOwnMarksAndLetters() {
        val own = "가ㄱA1 漢ㆍ.,!?'\"()[]-_/:;~‘’“”§（）！？～≠\n"

        assertEquals(emptyList<IntRange>(), missingPenMarkRanges(own))
        assertEquals(emptyList<IntRange>(), missingPenMarkRanges(""))
    }

    @Test
    fun pen_neverSplitsEmoji() {
        listOf(
            "♥\uFE0F 🤷\u200D♀\uFE0F 😀",
            "☝\uD83C\uDFFB ✌\uD83C\uDFFF",
            "♥\uFE0E",
        ).forEach { emoji ->
            assertEquals(emoji, emptyList<IntRange>(), missingPenMarkRanges(emoji))
        }
        // 피부색이 아닌 이모지 앞의 부호는 그대로 보정한다.
        assertEquals(listOf(0..0), missingPenMarkRanges("♥\uD83C\uDF39"))
    }

    private fun quoteStyle(font: QuoteFont) =
        inklingTypography.withQuoteTypeface(font.toInklingQuoteTypeface()).quoteList

    private companion object {
        const val MARKED_QUOTE = "『데미안』, 「알」… 새는—— “투쟁”한다."
    }
}
