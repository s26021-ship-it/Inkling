package com.project.inkling.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class HighlightBoardTest {
    private val text = "하나 둘 셋 넷 다섯 여섯"

    private fun spans(board: HighlightBoard) = board.highlights.map { it.span }

    @Test
    fun paint_keepsPickOrderAndMarksLatest() {
        val board = HighlightBoard().paint(TextSpan(7, 8)).paint(TextSpan(0, 2))

        assertEquals(listOf(TextSpan(7, 8), TextSpan(0, 2)), spans(board))
        assertEquals(2, board.latestId)
    }

    @Test
    fun paint_mergesOverlappingIntoEarliest() {
        val board = HighlightBoard()
            .paint(TextSpan(0, 4))
            .paint(TextSpan(7, 10))
            .paint(TextSpan(3, 8))

        assertEquals(listOf(Highlight(1, TextSpan(0, 10))), board.highlights)
        assertEquals(1, board.latestId)
    }

    @Test
    fun paint_doesNotMergeTouchingSpans() {
        val board = HighlightBoard().paint(TextSpan(0, 2)).paint(TextSpan(2, 4))

        assertEquals(listOf(TextSpan(0, 2), TextSpan(2, 4)), spans(board))
    }

    @Test
    fun paint_sameSpanAgainChangesNothing() {
        val board = HighlightBoard().paint(TextSpan(0, 4))

        assertSame(board, board.paint(TextSpan(1, 3)))
    }

    @Test
    fun erase_middleSplitsAndTrimsSpaces() {
        val board = HighlightBoard().paint(TextSpan(0, text.length))

        val erased = board.erase(TextSpan(5, 8), text)

        assertEquals(listOf(TextSpan(0, 4), TextSpan(9, text.length)), spans(erased))
        assertEquals(listOf(1, 2), erased.highlights.map { it.id })
    }

    @Test
    fun erase_outsideChangesNothing() {
        val board = HighlightBoard().paint(TextSpan(0, 2))

        assertSame(board, board.erase(TextSpan(5, 8), text))
    }

    @Test
    fun remove_movesLatestToRemaining() {
        val board = HighlightBoard().paint(TextSpan(0, 2)).paint(TextSpan(5, 6))

        assertEquals(1, board.remove(2).latestId)
        assertEquals(null, board.remove(2).remove(1).latestId)
    }

    @Test
    fun resize_changesOneSpan() {
        val board = HighlightBoard().paint(TextSpan(0, 2))

        assertEquals(listOf(Highlight(1, TextSpan(0, 6))), board.resize(1, TextSpan(0, 6)).highlights)
    }

    @Test
    fun resize_overAnotherMergesAtEarlierPosition() {
        val board = HighlightBoard().paint(TextSpan(0, 2)).paint(TextSpan(9, 12))

        val resized = board.resize(2, TextSpan(1, 12))

        assertEquals(listOf(Highlight(1, TextSpan(0, 12))), resized.highlights)
        assertEquals(1, resized.latestId)
    }

    @Test
    fun movedEdge_neverCrossesTheOtherEnd() {
        val span = TextSpan(3, 8)

        assertEquals(TextSpan(7, 8), span.movedEdge(HandleEdge.START, 20))
        assertEquals(TextSpan(3, 4), span.movedEdge(HandleEdge.END, 0))
        assertEquals(TextSpan(0, 8), span.movedEdge(HandleEdge.START, 0))
    }

    @Test
    fun trimmedSpan_dropsPiecesWithoutLetterOrDigit() {
        assertNull(trimmedSpan("가. 나", 1, 3))
        assertEquals(TextSpan(0, 2), trimmedSpan("가. 나", 0, 3))
        assertEquals(TextSpan(0, 2), trimmedSpan("92", 0, 2))
    }

    @Test
    fun erase_leavesNoPunctuationOnlyHighlight() {
        val text = "가나다. 라"
        val board = HighlightBoard().paint(TextSpan(0, 4)).erase(TextSpan(0, 3), text)

        assertEquals(emptyList<Highlight>(), board.highlights)
    }

    @Test
    fun within_dropsHighlightsPastTheText() {
        val board = HighlightBoard().paint(TextSpan(0, 2)).paint(TextSpan(5, 8))

        val kept = board.within("하나 둘")

        assertEquals(listOf(TextSpan(0, 2)), spans(kept))
        assertEquals(kept.highlights.single().id, kept.latestId)
        assertEquals(emptyList<TextSpan>(), spans(board.within(null)))
        assertNull(board.within(null).latestId)
        assertSame(board, board.within(text))
    }
}
