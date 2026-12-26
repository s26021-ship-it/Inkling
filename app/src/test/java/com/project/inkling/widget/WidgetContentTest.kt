package com.project.inkling.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetContentTest {
    @Test
    fun dailyContent_withoutQuotes_isEmpty() = runTest {
        val fixture = RecordTestFixture(backgroundScope)

        assertEquals(
            DailyWidgetContent.Empty,
            observeDailyWidgetContent(fixture.quotes).first(),
        )
    }

    @Test
    fun dailyContent_showsDailyQuoteWithBook() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("book", title = "데미안", author = "헤르만 헤세"))
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("quote")))

        assertEquals(
            DailyWidgetContent.Shown(
                quoteId = "quote",
                text = "문장 quote",
                bookTitle = "데미안",
                author = "헤르만 헤세",
                page = sampleNewQuote("quote").page,
            ),
            observeDailyWidgetContent(fixture.quotes).first(),
        )
    }

    @Test
    fun dailyContent_neverShowsQuotePendingDelete() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("book"))
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("quote")))
        observeDailyWidgetContent(fixture.quotes).first()

        fixture.quotes.deleteQuote("quote")

        assertEquals(
            DailyWidgetContent.Empty,
            observeDailyWidgetContent(fixture.quotes).first(),
        )
    }

    @Test
    fun dailyContent_showsTheNextQuoteWhileTheDailyQuoteIsPendingDelete() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("book"))
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("1"), sampleNewQuote("2")))
        observeDailyWidgetContent(fixture.quotes).first()

        fixture.quotes.deleteQuote("1")

        val content = observeDailyWidgetContent(fixture.quotes).first()
        assertEquals("2", (content as? DailyWidgetContent.Shown)?.quoteId)
    }

    @Test
    fun monthCount_countsOnlyTheMonthOfSubscription() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("book"))
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("december")))
        val counts = observeMonthQuoteCount(fixture.quotes, fixture.time)
        assertEquals(1, counts.first())

        fixture.time.advanceBy(30.days)

        assertEquals(0, counts.first())
    }

    @Test
    fun quoteCard_usesLargeMarksWhenTwoQuoteLinesStillFit() {
        assertEquals(QuoteCardLayout(24.dp, true, 3), layout(212.dp, isLargeFont = false))
        assertEquals(QuoteCardLayout(16.dp, true, 2), layout(170.dp, isLargeFont = false))
    }

    @Test
    fun quoteCard_dropsDecorationForLargeFontOrLowHeight() {
        assertEquals(QuoteCardLayout(null, true, 5), layout(212.dp, isLargeFont = true))
        assertEquals(QuoteCardLayout(null, true, 2), layout(110.dp, isLargeFont = false))
        assertEquals(QuoteCardLayout(null, false, 1), layout(60.dp, isLargeFont = false))
    }

    private fun layout(height: Dp, isLargeFont: Boolean) = quoteCardLayout(
        height = height,
        isLargeFont = isLargeFont,
        markSize = 24.dp,
        headerLine = 22.dp,
        quoteLine = 29.dp,
        sourceLine = 19.dp,
    )

    @Test
    fun wholeLines_countsLinesInTheSpaceLeft() {
        assertEquals(3, wholeLines(height = 211.dp, reserved = 64.dp, lineHeight = 40.dp))
        assertEquals(0, wholeLines(height = 60.dp, reserved = 64.dp, lineHeight = 40.dp))
    }

    @Test
    fun isLargeWidgetFont_startsAt130Percent() {
        assertEquals(false, isLargeWidgetFont(1.15f))
        assertEquals(true, isLargeWidgetFont(1.3f))
    }
}
