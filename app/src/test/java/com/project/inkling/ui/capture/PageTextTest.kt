package com.project.inkling.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageTextTest {
    private val page = BookPage(
        lines = listOf(
            PageLine("첫 문장이야. 둘째는 무엇", LineJoiner.WITHIN_WORD),
            PageLine("인지 몰라.", LineJoiner.PARAGRAPH),
            PageLine("끝 문장?! 그리고"),
            PageLine("3.5점이다"),
        ),
    )

    private fun sentences(text: String) = sentenceRanges(text).map { quoteText(text, it) }

    @Test
    fun text_joinsWordsBrokenAcrossLines() {
        assertEquals("첫 문장이야. 둘째는 무엇인지 몰라.\n끝 문장?! 그리고 3.5점이다", page.text)
    }

    @Test
    fun sentences_splitAtPunctuationAndParagraph() {
        assertEquals(
            listOf("첫 문장이야.", "둘째는 무엇인지 몰라.", "끝 문장?!", "그리고 3.5점이다"),
            sentences(page.text),
        )
    }

    @Test
    fun sentences_keepClosingQuote() {
        assertEquals(listOf("\"안녕.\"", "다음"), sentences("\"안녕.\" 다음"))
    }

    @Test
    fun sentenceAt_betweenSentencesIsNull() {
        assertNull(sentenceAt("하나. 둘.", 3))
    }

    @Test
    fun linedText_mapsOffsetsBothWays() {
        val lined = page.toLinedText()

        page.text.indices.forEach { offset ->
            val displayOffset = lined.toDisplay(offset)
            assertEquals(offset, lined.toLogical(displayOffset))
            if (!page.text[offset].isWhitespace()) {
                assertEquals(page.text[offset], lined.text[displayOffset])
            }
        }
    }

    @Test
    fun arbitraryText_splitsIntoSentencesByParagraph() {
        val text = "아무 글이나 받아요. 긴 줄은 화면에서 바꿔요.\n\n새 문단"

        val arbitrary = bookPageOf(text)

        assertEquals(text, arbitrary.text)
        assertNull(arbitrary.pageNumber)
        assertEquals(
            listOf("아무 글이나 받아요.", "긴 줄은 화면에서 바꿔요.", "새 문단"),
            sentences(arbitrary.text),
        )
    }
}
