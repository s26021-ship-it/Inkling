package com.project.inkling.data.repository

import com.project.inkling.domain.Quote
import com.project.inkling.domain.QuoteSort
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 목록을 나눠 읽어도 묶음, 개수, 순서가 메모리 저장소와 같은지 본다. */
class RoomQuoteGroupsTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    @Test
    fun collapsedGroups_showThreeAndExpandedOneShowsAll() = runBlocking<Unit> {
        val fixture = fixtureOf(
            quotesAt("d", 5, "2026-12-10T00:00:00Z") + quotesAt("n", 2, "2026-11-10T00:00:00Z"),
        )

        val collapsed = fixture.read(request())
        assertEquals(listOf("month-2026-12", "month-2026-11"), collapsed.groups.map { it.key })
        assertEquals(listOf(5, 2), collapsed.groups.map { it.totalCount })
        assertEquals(listOf(3, 2), collapsed.groups.map { it.quotes.size })
        assertEquals(7, collapsed.totalCount)
        assertFalse(collapsed.hasMore)

        val expanded = fixture.read(request(expandedKeys = setOf("month-2026-12")))
        assertEquals(listOf(5, 2), expanded.groups.map { it.quotes.size })
    }

    @Test
    fun rowLimit_stopsAtTheSixtiethRow() = runBlocking<Unit> {
        listOf(60 to false, 61 to true).forEach { (quoteCount, hasMore) ->
            val fixture = fixtureOf(quotesAt("d", quoteCount, "2026-12-10T00:00:00Z"))

            val loaded = fixture.read(request(expandedKeys = setOf("month-2026-12")))

            assertEquals(60, loaded.groups.single().quotes.size)
            assertEquals(quoteCount, loaded.groups.single().totalCount)
            assertEquals(hasMore, loaded.hasMore)
        }
    }

    @Test
    fun groupBelowTheLimit_isHiddenUntilRead() = runBlocking<Unit> {
        val fixture = fixtureOf(
            quotesAt("d", 60, "2026-12-10T00:00:00Z") + quotesAt("n", 1, "2026-11-10T00:00:00Z"),
        )
        listOf(QuoteSort.LATEST to setOf("month-2026-12"), QuoteSort.BOOK to setOf("book-book"))
            .forEach { (sort, expandedKeys) ->
                val loaded = fixture.read(request(sort = sort, expandedKeys = expandedKeys))
                assertEquals(1, loaded.groups.size)
                assertTrue(loaded.hasMore)
            }

        val next = fixture.read(request(expandedKeys = setOf("month-2026-12"), rowLimit = 120))
        assertEquals(listOf(60, 1), next.groups.map { it.quotes.size })
        assertFalse(next.hasMore)
    }

    @Test
    fun readingMore_neitherRepeatsNorSkipsQuotesWithTheSameTime() = runBlocking<Unit> {
        val fixture = fixtureOf(quotesAt("d", 150, "2026-12-10T00:00:00Z"))

        listOf(QuoteSort.LATEST, QuoteSort.BOOK).forEach { sort ->
            val all = fixture.quotes.observeQuotes(sort = sort).first().map { it.quote.id }
            assertEquals(150, all.toSet().size)
            listOf(60, 120, 180).forEach { rowLimit ->
                val loaded = fixture.read(request("문장", sort, rowLimit = rowLimit))
                assertEquals(all.take(rowLimit), loaded.groups.single().quotes.map { it.quote.id })
            }
        }
    }

    @Test
    fun manyMonthsAndBooks_matchTheMemoryRepository() = runBlocking<Unit> {
        val books = listOf("나", "a", "B", "나").mapIndexed { index, title ->
            sampleNewBook("book$index", title).toBook(Instant.EPOCH)
        }
        val quotes = (0 until 1_400).map { index ->
            val createdAt = YearMonth.of(1900, 1).plusMonths(index % 1_300L).atDay(1 + index % 28)
                .atStartOfDay(SEOUL).toInstant()
            sampleNewQuote("q$index", page = (index % 5).takeIf { it > 0 })
                .toQuote("book${index % 4}", createdAt)
        }
        val records = InitialRecords(books, quotes)
        val room = RecordTestFixture(records)
        val memory = InMemoryQuoteRepository(
            InMemoryRecordStore(FixedRecordsProvider(records), room.applicationScope),
            room.time,
        )

        QuoteSort.entries.forEach { sort ->
            listOf("", "문장 q1", "없는 말").forEach { query ->
                listOf(1, 60, 5_000).forEach { rowLimit ->
                    val expandedKeys = setOf("book-book1", "month-2008-04")
                    val request = request(query, sort, expandedKeys, rowLimit)
                    assertEquals(
                        "$request",
                        memory.observeQuoteGroups(request).first(),
                        room.read(request),
                    )
                }
            }
        }
    }

    @Test
    fun months_areSplitAtMidnightOfTheDeviceZone() = runBlocking<Unit> {
        val seoulNovember = Instant.parse("2026-11-30T14:59:59.999Z")
        assertMonths(SEOUL, seoulNovember, "2026-11", "2026-12")

        // 서머타임은 3월 8일에 시작하고 11월 1일에 끝난다. 달의 앞뒤 시차가 서로 다르다.
        assertMonths(NEW_YORK, Instant.parse("2026-03-01T04:59:59.999Z"), "2026-02", "2026-03")
        assertMonths(NEW_YORK, Instant.parse("2026-04-01T03:59:59.999Z"), "2026-03", "2026-04")
        assertMonths(NEW_YORK, Instant.parse("2026-11-01T03:59:59.999Z"), "2026-10", "2026-11")
        assertMonths(NEW_YORK, Instant.parse("2026-12-01T04:59:59.999Z"), "2026-11", "2026-12")
    }

    @Test
    fun search_isLiteralAndIgnoresMissingThoughts() = runBlocking<Unit> {
        val texts = listOf("100%", "1000", "a_b", "acb", """c\d""", "cd", "ABC")
        val fixture = createBookFixture()
        fixture.quotes.addQuotes(
            "book",
            texts.map { text -> sampleNewQuote(text).copy(text = text) } +
                sampleNewQuote("thought", thought = "생각"),
        )

        suspend fun found(query: String): List<String> {
            val fromGroups = fixture.read(request(query)).groups
                .flatMap { it.quotes }
                .map { it.quote.id }
            assertEquals(fixture.quotes.observeQuotes(query).first().map { it.quote.id }, fromGroups)
            return fromGroups
        }

        assertEquals(listOf("100%"), found("0%"))
        assertEquals(listOf("a_b"), found("_"))
        assertEquals(listOf("""c\d"""), found("""\"""))
        assertEquals(listOf("ABC"), found("abc"))
        assertEquals(listOf("thought"), found("생각"))
        assertEquals(emptyList<String>(), found("'; DROP TABLE Quote; --"))
        assertEquals(8, fixture.quotes.observeQuoteCount().first())
    }

    @Test
    fun veryLongQuery_isStillSearched() = runBlocking<Unit> {
        val longText = "가".repeat(20_000)
        val fixture = createBookFixture("other")
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("long").copy(text = "앞 $longText")))

        assertEquals(
            listOf("long"),
            fixture.quotes.observeQuotes(longText).first().map { it.quote.id },
        )
        assertTrue(fixture.books.observeBooks(query = longText).first().isEmpty())
    }

    private suspend fun assertMonths(
        zone: ZoneId,
        lastMoment: Instant,
        before: String,
        after: String,
    ) {
        val fixture = fixtureOf(
            quotesAt("last", 1, lastMoment.toString()) +
                quotesAt("first", 1, lastMoment.plusMillis(1).toString()),
        )
        fixture.time.currentZone = zone

        val groups = fixture.read(request()).groups
        assertEquals(listOf("month-$after", "month-$before"), groups.map { it.key })
        assertEquals(listOf("first0", "last0"), groups.map { it.quotes.single().quote.id })
        listOf(before, after).forEach { month ->
            assertEquals(1, fixture.quotes.observeQuoteCount(YearMonth.parse(month)).first())
        }
    }

    private suspend fun RecordTestFixture.read(request: QuoteGroupRequest): LoadedQuoteGroups =
        quotes.observeQuoteGroups(request).first()

    private fun request(
        query: String = "",
        sort: QuoteSort = QuoteSort.LATEST,
        expandedKeys: Set<String> = emptySet(),
        rowLimit: Int = 60,
    ) = QuoteGroupRequest(query, sort, collapsedSize = 3, expandedKeys, rowLimit)

    private fun quotesAt(prefix: String, count: Int, createdAt: String) =
        List(count) { index ->
            sampleNewQuote("$prefix$index").toQuote("book", Instant.parse(createdAt))
        }

    private fun fixtureOf(quotes: List<Quote>) = RecordTestFixture(
        InitialRecords(listOf(sampleNewBook("book").toBook(Instant.EPOCH)), quotes),
    )

    private companion object {
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    }
}
