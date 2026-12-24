package com.project.inkling.data.sample

import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.DailyQuoteState
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleDataTest {
    private val sampleRecords = SampleRecordsProvider(FakeCurrentTime()).createInitialRecords()

    @Test
    fun books_followTheShelfOrderInBothSorts() = runTest {
        val fixture = createFixture()
        val expectedBooks = listOf(
            "어린 왕자" to 3,
            "데미안" to 3,
            "1984" to 5,
            "노인과 바다" to 4,
            "변신" to 2,
            "동물농장" to 1,
            "달빛 서재" to 0,
        )

        listOf(BookSort.RECENTLY_ADDED, BookSort.RATING_HIGH).forEach { sort ->
            val shelfBooks = fixture.books.observeBooks(sort = sort).first()
            assertEquals(expectedBooks, shelfBooks.map { it.book.title to it.quoteCount })
        }
    }

    @Test
    fun onlyManualBook_hasCoverColor() {
        val coloredBook = sampleRecords.books.single { book -> book.coverColor != null }

        assertEquals("달빛 서재", coloredBook.title)
        assertEquals(CoverColor.DEFAULT_MANUAL, coloredBook.coverColor)
    }

    @Test
    fun dailyQuote_isTheDemianQuoteOfTheHomeScreen() = runTest {
        val dailyState = createFixture().quotes.observeDailyQuote().first() as DailyQuoteState.Shown

        assertEquals("데미안", dailyState.quote.book.title)
        assertEquals(98, dailyState.quote.quote.page)
        assertTrue(dailyState.quote.quote.text.startsWith("새는 알에서"))
    }

    @Test
    fun placeholders_areMarkedAndOlderThanNamedQuotes() {
        val time = FakeCurrentTime()
        val placeholders = sampleRecords.quotes.filter { it.text.startsWith("견본 문장") }

        assertEquals(12, placeholders.size)
        placeholders.forEach { quote ->
            val savedOn = quote.createdAt.atZone(time.zone()).toLocalDate()
            assertTrue(savedOn.isBefore(LocalDate.of(2026, 12, 17)))
        }
    }

    @Test
    fun longTexts_haveNoFixedLineBreaks() {
        val longTexts = sampleRecords.books.flatMap { listOf(it.review, it.description) } +
            sampleRecords.quotes.map { it.thought }

        longTexts.filterNotNull().forEach { text -> assertFalse(text.contains('\n')) }
    }

    @Test
    fun sampleSearch_findsByTitleOrAuthorAndMatchesTheShelf() = runTest {
        val searchRepository = SampleBookSearchRepository()
        val demianBooks = searchRepository.searchBooks("데미안")

        assertEquals(3, demianBooks.size)
        assertEquals(3, searchRepository.searchBooks("카뮈").size)
        assertTrue(searchRepository.searchBooks("없는 책").isEmpty())
        assertEquals(
            mapOf(0 to "sample-book-demian"),
            createFixture().books.observeShelfMatches(demianBooks).first(),
        )
    }

    private fun TestScope.createFixture() = RecordTestFixture(backgroundScope, sampleRecords)

    private suspend fun SampleBookSearchRepository.searchBooks(query: String) =
        (search(query) as BookSearchOutcome.Found).books
}
