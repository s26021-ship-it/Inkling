package com.project.inkling.data.repository

import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.QuoteSort
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InMemoryQuoteRepositoryTest {
    @Test
    fun addQuotes_skipsExistingAndRepeatedIds() = runTest {
        val fixture = createFixture()
        val firstQuotes = listOf(sampleNewQuote("1"), sampleNewQuote("2"))

        assertEquals(AddQuotesResult.Added(2), fixture.quotes.addQuotes("book", firstQuotes))
        assertEquals(AddQuotesResult.Added(0), fixture.quotes.addQuotes("book", firstQuotes))
        assertEquals(
            AddQuotesResult.Added(1),
            fixture.quotes.addQuotes(
                "book",
                listOf(
                    sampleNewQuote("1").copy(text = "덮어쓰면 안 됨"),
                    sampleNewQuote("3"),
                    sampleNewQuote("3"),
                ),
            ),
        )

        assertEquals(3, fixture.quotes.observeQuoteCount().first())
        assertEquals("문장 1", fixture.quotes.observeQuote("1").first()!!.quote.text)
    }

    @Test
    fun addQuotes_savesNothingWithoutBook() = runTest {
        val fixture = createFixture()

        assertEquals(
            AddQuotesResult.BookNotFound,
            fixture.quotes.addQuotes("missing", listOf(sampleNewQuote("1"))),
        )
        assertEquals(0, fixture.quotes.observeQuoteCount().first())
    }

    @Test
    fun latestSort_keepsSavedOrderForSameTime() = runTest {
        val fixture = createFixture()
        fixture.addQuotes("z", "a")
        fixture.time.advanceBy(1.hours)
        fixture.addQuotes("y", "b")

        val expectedIds = listOf("y", "b", "z", "a")
        assertEquals(expectedIds, fixture.quoteIds())
        assertEquals(
            expectedIds,
            fixture.quotes.observeBookQuotes("book", BookQuoteSort.LATEST).first().map { it.id },
        )
        assertEquals(
            expectedIds.take(3),
            fixture.quotes.observeRecentQuotes(limit = 3).first().map { it.quote.id },
        )
    }

    @Test
    fun pageSort_putsOlderFirstOnSamePageAndNoPageLast() = runTest {
        val fixture = createFixture()
        fixture.quotes.addQuotes(
            "book",
            listOf(sampleNewQuote("none"), sampleNewQuote("z", page = 98), sampleNewQuote("y", page = 98)),
        )
        fixture.time.advanceBy(1.hours)
        fixture.quotes.addQuotes(
            "book",
            listOf(sampleNewQuote("a", page = 98), sampleNewQuote("nine", page = 9)),
        )

        assertEquals(
            listOf("nine", "z", "y", "a", "none"),
            fixture.quotes.observeBookQuotes("book", BookQuoteSort.PAGE).first().map { it.id },
        )
    }

    @Test
    fun bookSort_groupsBooksWithSameTitle() = runTest {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("same", title = "book"))
        fixture.books.addBook(sampleNewBook("first", title = "a"))
        fixture.quotes.addQuotes("same", listOf(sampleNewQuote("s2", 2), sampleNewQuote("s4", 4)))
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("b3", 3), sampleNewQuote("b1", 1)))
        fixture.quotes.addQuotes("first", listOf(sampleNewQuote("f9", 9)))

        assertEquals(
            listOf("f9", "b1", "b3", "s2", "s4"),
            fixture.quoteIds(sort = QuoteSort.BOOK),
        )
    }

    @Test
    fun search_looksInTextThoughtTitleAndAuthorLiterally() = runTest {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("other", title = "데미안", author = "헤세"))
        fixture.quotes.addQuotes("other", listOf(sampleNewQuote("o")))
        fixture.quotes.addQuotes(
            "book",
            listOf(sampleNewQuote("t", thought = "50%의 생각"), sampleNewQuote("x")),
        )

        assertEquals(listOf("x"), fixture.quoteIds(query = "문장 x"))
        assertEquals(listOf("t"), fixture.quoteIds(query = "0%"))
        assertEquals(listOf("o"), fixture.quoteIds(query = "미안"))
        assertEquals(listOf("o"), fixture.quoteIds(query = "헤세"))
        assertEquals(emptyList<String>(), fixture.quoteIds(query = "_"))
    }

    @Test
    fun monthlyCount_followsTheCurrentZone() = runTest {
        val fixture = createFixture()
        fixture.time.instant = Instant.parse("2026-11-30T16:00:00Z")
        fixture.addQuotes("1")
        val december = YearMonth.of(2026, 12)

        assertEquals(1, fixture.quotes.observeQuoteCount(december).first())
        fixture.time.currentZone = ZoneId.of("UTC")
        assertEquals(0, fixture.quotes.observeQuoteCount(december).first())
    }

    @Test
    fun thoughtAt_changesOnlyWithThoughtText() = runTest {
        val fixture = createFixture()
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("1", thought = "생각")))
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("empty", thought = " ")))
        val savedAt = fixture.time.now()
        assertEquals(savedAt, fixture.quote("1").thoughtAt)
        assertNull(fixture.quote("empty").thought)
        assertNull(fixture.quote("empty").thoughtAt)

        fixture.time.advanceBy(1.hours)
        fixture.quotes.updateQuote("1", "book", "고친 문장", page = 3, thought = "생각")
        assertEquals("고친 문장", fixture.quote("1").text)
        assertEquals(savedAt, fixture.quote("1").thoughtAt)
        assertEquals(fixture.time.now(), fixture.quote("1").updatedAt)

        fixture.quotes.updateThought("1", "바뀐 생각")
        assertEquals(fixture.time.now(), fixture.quote("1").thoughtAt)

        fixture.quotes.updateThought("1", "")
        assertNull(fixture.quote("1").thought)
        assertNull(fixture.quote("1").thoughtAt)
    }

    @Test
    fun updateQuote_movesToAnotherBookOnlyWhenItExists() = runTest {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("other"))
        fixture.addQuotes("1")

        assertEquals(
            UpdateQuoteResult.BookNotFound,
            fixture.quotes.updateQuote("1", "missing", "글", page = null, thought = null),
        )
        assertEquals("book", fixture.quote("1").bookId)
        assertEquals(
            UpdateQuoteResult.Updated,
            fixture.quotes.updateQuote("1", "other", "글", page = null, thought = null),
        )
        assertEquals("other", fixture.quotes.observeQuote("1").first()!!.book.id)
    }

    @Test
    fun missingOrPendingQuote_isReportedByEveryChange() = runTest {
        val fixture = createFixture()
        fixture.addQuotes("pending")
        fixture.quotes.deleteQuote("pending")

        listOf("missing", "pending").forEach { quoteId ->
            assertEquals(UpdateResult.NotFound, fixture.quotes.updateThought(quoteId, "생각"))
            assertEquals(
                UpdateQuoteResult.NotFound,
                fixture.quotes.updateQuote(quoteId, "book", "글", page = null, thought = null),
            )
            assertEquals(DeleteQuoteResult.NotFound, fixture.quotes.deleteQuote(quoteId))
        }
    }

    private suspend fun TestScope.createFixture(): RecordTestFixture {
        return RecordTestFixture(applicationScope = backgroundScope).also { fixture ->
            fixture.books.addBook(sampleNewBook("book"))
        }
    }

    private suspend fun RecordTestFixture.addQuotes(vararg quoteIds: String) {
        quotes.addQuotes("book", quoteIds.map { quoteId -> sampleNewQuote(quoteId) })
    }

    private suspend fun RecordTestFixture.quoteIds(
        query: String = "",
        sort: QuoteSort = QuoteSort.LATEST,
    ): List<String> = quotes.observeQuotes(query, sort).first().map { it.quote.id }

    private suspend fun RecordTestFixture.quote(quoteId: String) =
        quotes.observeQuote(quoteId).first()!!.quote
}
