package com.project.inkling.data.repository

import com.project.inkling.domain.BookInfo
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** InMemoryBookRepositoryTest(JVM)와 같은 약속을 DB 저장소에서 확인한다. */
class RoomBookRepositoryTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    @Test
    fun addBook_keepsExistingBookForSameId() = runBlocking<Unit> {
        val fixture = createFixture()

        assertEquals(AddBookResult.Added, fixture.books.addBook(sampleNewBook("a", title = "처음")))
        assertEquals(
            AddBookResult.AlreadyAdded,
            fixture.books.addBook(sampleNewBook("a", title = "나중")),
        )

        val savedBook = fixture.books.getBook("a")!!
        assertEquals("처음", savedBook.title)
        assertEquals(ReadingStatus.WANT, savedBook.status)
        assertEquals(1, fixture.books.observeBookCount().first())
    }

    @Test
    fun addBook_keepsEveryBookWhenCalledAtTheSameTime() = runBlocking<Unit> {
        val fixture = createFixture()

        withContext(Dispatchers.Default) {
            List(200) { index -> async { fixture.books.addBook(sampleNewBook("book-$index")) } }
                .awaitAll()
        }

        assertEquals(200, fixture.books.observeBookCount().first())
    }

    @Test
    fun coverColor_replacesCoverImage() = runBlocking<Unit> {
        val fixture = createFixture()
        val coverUrl = "https://example.com/cover.jpg"
        fixture.books.addBook(
            sampleNewBook("color")
                .copy(coverUrl = coverUrl, coverColor = CoverColor.DEFAULT_MANUAL),
        )
        fixture.books.addBook(sampleNewBook("image").copy(coverUrl = coverUrl))

        assertNull(fixture.books.getBook("color")!!.coverUrl)
        assertEquals(coverUrl, fixture.books.getBook("image")!!.coverUrl)

        fixture.books.updateBookInfo("image", sampleBookInfo(coverColor = null))
        assertEquals(coverUrl, fixture.books.getBook("image")!!.coverUrl)

        fixture.books.updateBookInfo("image", sampleBookInfo(coverColor = CoverColor(0x123456)))
        assertNull(fixture.books.getBook("image")!!.coverUrl)
        assertEquals(CoverColor(0x123456), fixture.books.getBook("image")!!.coverColor)

        fixture.books.updateBookInfo("image", sampleBookInfo(coverColor = null))
        assertEquals(CoverColor(0x123456), fixture.books.getBook("image")!!.coverColor)
    }

    @Test
    fun observeBooks_findsTitleOrAuthorLiterally() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("percent", title = "100% 독서", author = "A"))
        fixture.books.addBook(sampleNewBook("plain", title = "1000 독서", author = "B"))
        fixture.books.addBook(sampleNewBook("author", title = "소설", author = "Hermann_Hesse"))

        assertEquals(listOf("percent"), fixture.bookIds(query = "0%"))
        assertEquals(listOf("author"), fixture.bookIds(query = " hermann_ "))
        assertEquals(emptyList<String>(), fixture.bookIds(query = ".*"))
        assertEquals(3, fixture.bookIds(query = "  ").size)
    }

    @Test
    fun observeBooks_filtersByStatusAndCountsVisibleQuotes() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("reading").copy(status = ReadingStatus.READING))
        fixture.books.addBook(sampleNewBook("want"))
        fixture.quotes.addQuotes("reading", listOf(sampleNewQuote("1"), sampleNewQuote("2")))
        fixture.quotes.deleteQuote("1")

        val readingBook = fixture.books.observeBooks(status = ReadingStatus.READING)
            .first()
            .single()

        assertEquals("reading", readingBook.book.id)
        assertEquals(1, readingBook.quoteCount)
    }

    @Test
    fun recentlyAdded_breaksTiesById() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.addRatedBook("b", rating = null)
        fixture.addRatedBook("a", rating = null)
        fixture.time.advanceBy(1.hours)
        fixture.addRatedBook("c", rating = null)

        assertEquals(listOf("c", "a", "b"), fixture.bookIds(sort = BookSort.RECENTLY_ADDED))
    }

    @Test
    fun ratingSorts_keepUnratedLastAndBreakTiesByRecentlyAdded() = runBlocking<Unit> {
        val fixture = createFixture()
        listOf("none-old" to null, "low" to 2, "high-old" to 9, "none-new" to null, "high-new" to 9)
            .forEach { (id, rating) ->
                fixture.addRatedBook(id, rating)
                fixture.time.advanceBy(1.hours)
            }

        assertEquals(
            listOf("high-new", "high-old", "low", "none-new", "none-old"),
            fixture.bookIds(sort = BookSort.RATING_HIGH),
        )
        assertEquals(
            listOf("low", "high-new", "high-old", "none-new", "none-old"),
            fixture.bookIds(sort = BookSort.RATING_LOW),
        )
    }

    @Test
    fun titleSort_breaksTiesByRecentlyAdded() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("same-old", title = "나"))
        fixture.time.advanceBy(1.hours)
        fixture.books.addBook(sampleNewBook("same-new", title = "나"))
        fixture.books.addBook(sampleNewBook("first", title = "가"))

        assertEquals(
            listOf("first", "same-new", "same-old"),
            fixture.bookIds(sort = BookSort.TITLE),
        )
    }

    @Test
    fun observeShelfMatches_followsShelfChangesAndPrefersRecentBook() = runBlocking<Unit> {
        val fixture = createFixture()
        val results = listOf(
            BookSearchResult(title = "페스트", author = "알베르 카뮈"),
            BookSearchResult(title = "데미안", author = "헤르만 헤세"),
        )
        fixture.books.addBook(sampleNewBook("old", title = "데미안", author = "헤르만 헤세"))
        fixture.time.advanceBy(1.hours)
        fixture.books.addBook(sampleNewBook("new", title = "데미안", author = "헤르만 헤세"))

        assertEquals(mapOf(1 to "new"), fixture.books.observeShelfMatches(results).first())
        fixture.books.deleteBook("new")
        assertEquals(mapOf(1 to "old"), fixture.books.observeShelfMatches(results).first())
    }

    @Test
    fun findSameBooks_ignoresSpacesAndCaseAndCountsQuotes() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("a", title = "Demian  One", author = "Hesse"))
        fixture.quotes.addQuotes("a", listOf(sampleNewQuote("1")))

        val sameBook = fixture.books.findSameBooks(" demian one", "HESSE ").single()

        assertEquals("a", sameBook.book.id)
        assertEquals(1, sameBook.quoteCount)
        assertTrue(fixture.books.findSameBooks("demian one", "다른 저자").isEmpty())
    }

    @Test
    fun changeReadingStatus_canBeRestored() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("a"))

        val previousRecord = fixture.books.changeReadingStatus("a", ReadingStatus.FINISHED)!!

        assertEquals(ReadingRecord(ReadingStatus.WANT, null, null), previousRecord)
        assertEquals(LocalDate.of(2026, 12, 23), fixture.books.getBook("a")!!.endDate)
        assertEquals(1, fixture.books.observeFinishedCount(2026).first())
        assertEquals(0, fixture.books.observeFinishedCount(2025).first())

        assertEquals(UpdateResult.Updated, fixture.books.restoreReadingRecord("a", previousRecord))
        assertEquals(ReadingStatus.WANT, fixture.books.getBook("a")!!.status)
        assertNull(fixture.books.getBook("a")!!.endDate)
    }

    @Test
    fun finishedAgain_fillsEmptyEndDateAndCanBeRestored() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("a"))
        val emptyRecord = ReadingRecord(ReadingStatus.FINISHED, null, null)
        fixture.books.restoreReadingRecord("a", emptyRecord)

        assertEquals(emptyRecord, fixture.books.changeReadingStatus("a", ReadingStatus.FINISHED))
        assertEquals(LocalDate.of(2026, 12, 23), fixture.books.getBook("a")!!.endDate)

        fixture.books.restoreReadingRecord("a", emptyRecord)
        assertNull(fixture.books.getBook("a")!!.endDate)
    }

    @Test
    fun saveReview_rejectsInvalidPeriodWithoutChanges() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("a"))
        val bookBefore = fixture.books.getBook("a")

        val saveResult = fixture.saveReview(
            startDate = LocalDate.of(2026, 11, 20),
            endDate = LocalDate.of(2026, 11, 2),
        )

        assertEquals(SaveReviewResult.InvalidPeriod, saveResult)
        assertEquals(bookBefore, fixture.books.getBook("a"))
    }

    @Test
    fun saveReview_keepsEmptyEndDateAndUpdatesReviewedAtOnlyWhenReviewChanges(): Unit = runBlocking {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("a"))
        val firstReviewedAt = fixture.time.now()

        assertEquals(SaveReviewResult.Saved, fixture.saveReview(review = "감상"))
        assertNull(fixture.books.getBook("a")!!.endDate)

        fixture.time.advanceBy(1.days)
        fixture.saveReview(rating = 3, review = "감상")
        assertEquals(3, fixture.books.getBook("a")!!.rating)
        assertEquals(firstReviewedAt, fixture.books.getBook("a")!!.reviewedAt)

        fixture.saveReview(review = "바뀐 감상")
        assertEquals(fixture.time.now(), fixture.books.getBook("a")!!.reviewedAt)

        fixture.saveReview(review = " ")
        assertNull(fixture.books.getBook("a")!!.review)
        assertNull(fixture.books.getBook("a")!!.reviewedAt)
    }

    @Test
    fun saveReview_storesZeroRatingAsNoneAndRejectsOutOfRange() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("a"))

        listOf(1 to 1, 10 to 10, 0 to null).forEach { (rating, savedRating) ->
            assertEquals(SaveReviewResult.Saved, fixture.saveReview(rating = rating))
            assertEquals(savedRating, fixture.books.getBook("a")!!.rating)
        }

        fixture.saveReview(rating = 7)
        listOf(-1, 11).forEach { rating ->
            assertEquals(SaveReviewResult.InvalidRating, fixture.saveReview(rating = rating))
            assertEquals(7, fixture.books.getBook("a")!!.rating)
        }
    }

    @Test
    fun missingBook_isReportedByEveryChange() = runBlocking<Unit> {
        val fixture = createFixture()

        assertEquals(
            UpdateResult.NotFound,
            fixture.books.updateBookInfo("a", sampleBookInfo(coverColor = null)),
        )
        assertNull(fixture.books.changeReadingStatus("a", ReadingStatus.READING))
        assertEquals(
            UpdateResult.NotFound,
            fixture.books.restoreReadingRecord("a", ReadingRecord(ReadingStatus.WANT, null, null)),
        )
        assertEquals(SaveReviewResult.NotFound, fixture.saveReview())
        assertEquals(DeleteResult.NotFound, fixture.books.deleteBook("a"))
        assertNull(fixture.books.observeBook("a").first())
    }

    @Test
    fun deleteBook_removesPendingQuoteDailyPickAndLastSelectedBook() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("a"))
        fixture.books.addBook(sampleNewBook("b"))
        fixture.quotes.addQuotes("a", listOf(sampleNewQuote("pending"), sampleNewQuote("visible")))
        fixture.settings.setLastSelectedBook("a")
        assertTrue(fixture.quotes.observeDailyQuote().first() is DailyQuoteState.Shown)
        fixture.quotes.deleteQuote("pending", undoWindow = Duration.INFINITE)

        assertEquals(DeleteResult.Deleted, fixture.books.deleteBook("a"))

        assertNull(fixture.books.getBook("a"))
        assertEquals(1, fixture.books.observeBookCount().first())
        assertEquals(0, fixture.quotes.observeQuoteCount().first())
        assertEquals(false, fixture.quotes.restoreQuote("pending"))
        assertEquals(DailyQuoteState.None, fixture.quotes.observeDailyQuote().first())
        assertNull(fixture.settings.observeSettings().first().lastSelectedBookId)
    }

    @Test
    fun deleteBook_keepsOtherLastSelectedBook() = runBlocking<Unit> {
        val fixture = createFixture()
        fixture.books.addBook(sampleNewBook("a"))
        fixture.books.addBook(sampleNewBook("b"))
        fixture.settings.setLastSelectedBook("b")

        fixture.books.deleteBook("a")

        assertEquals("b", fixture.settings.observeSettings().first().lastSelectedBookId)
    }

    private fun createFixture() = RecordTestFixture()

    private suspend fun RecordTestFixture.bookIds(
        query: String = "",
        sort: BookSort = BookSort.RECENTLY_ADDED,
    ): List<String> {
        return books.observeBooks(query = query, sort = sort).first().map { it.book.id }
    }

    private suspend fun RecordTestFixture.addRatedBook(id: String, rating: Int?) {
        books.addBook(sampleNewBook(id))
        books.saveReview(id, ReadingStatus.FINISHED, rating, null, null, null)
    }

    private suspend fun RecordTestFixture.saveReview(
        rating: Int? = null,
        startDate: LocalDate? = null,
        endDate: LocalDate? = null,
        review: String? = null,
    ): SaveReviewResult {
        return books.saveReview("a", ReadingStatus.FINISHED, rating, startDate, endDate, review)
    }

    private fun sampleBookInfo(coverColor: CoverColor?) = BookInfo(
        title = "고친 제목",
        author = "고친 저자",
        publisher = null,
        publishYear = null,
        pageCount = null,
        coverColor = coverColor,
    )
}
