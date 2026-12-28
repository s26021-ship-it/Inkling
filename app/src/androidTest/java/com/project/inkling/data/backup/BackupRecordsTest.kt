package com.project.inkling.data.backup

import android.database.sqlite.SQLiteBlobTooBigException
import com.project.inkling.data.repository.CloseFixturesRule
import com.project.inkling.data.repository.DeleteQuoteResult
import com.project.inkling.data.repository.PURGE_MARGIN
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.createBookFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.BookInfo
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 저장소의 시각은 서울 기준 2026-12-23에 멈춰 있다. */
class BackupRecordsTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    private val today = "2026-12-23"

    @Test
    fun backup_restoresTheSameRecordsIntoAnEmptyDatabase() = runBlocking<Unit> {
        val source = createBookFixture()
        source.books.updateBookInfo(
            "book",
            BookInfo("제목", "저자", "출판사", 2020, 300, CoverColor(0x1F2A44)),
        )
        source.books.saveReview(
            "book", ReadingStatus.FINISHED, 9,
            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 20), "감상",
        )
        // 한 번에 저장해 시각이 같으므로 순서는 저장한 순서로만 알 수 있다.
        source.quotes.addQuotes(
            "book",
            listOf(
                sampleNewQuote("z", page = 3, thought = "생각"),
                sampleNewQuote("a"),
                sampleNewQuote("m"),
            ),
        )
        source.dailyQuoteId()
        val target = RecordTestFixture()

        val decoded = BackupCodec.decode(BackupCodec.encode(source.backup().read()))
        val imported = target.backup().merge((decoded as DecodedBackup.Valid).file)

        assertEquals(ImportedCounts(books = 1, quotes = 3), imported)
        assertEquals(source.books.observeBooks().first(), target.books.observeBooks().first())
        assertEquals(source.quotes.observeQuotes().first(), target.quotes.observeQuotes().first())
        assertEquals(listOf("z", "a", "m"), target.texts(QUOTE_ORDER))
        assertEquals(source.texts(DAILY_PICKS), target.texts(DAILY_PICKS))
        assertEquals(1, target.texts(DAILY_PICKS).size)
    }

    @Test
    fun backup_leavesOutQuotesWaitingForDeletionWithTheirDailyPicks() = runBlocking<Unit> {
        val fixture = createBookFixture("1", "2")
        assertEquals("1", fixture.dailyQuoteId())
        fixture.deleteAndGetId("1")

        val file = fixture.backup().read()

        assertEquals(listOf("2"), file.quotes.map(BackupQuote::id))
        assertTrue(file.dailyPicks.isEmpty())
    }

    @Test
    fun import_keepsDeviceRecordsAndAddsOnlyMissingOnesAfterThem() = runBlocking<Unit> {
        val fixture = createBookFixture("2", "1")
        val file = backupOf(
            books = listOf(sampleBook("book").copy(title = "파일의 제목"), sampleBook("other")),
            quotes = listOf(
                sampleQuote("9", "book"),
                sampleQuote("1", "other").copy(text = "파일의 글"),
                sampleQuote("8", "other"),
            ),
        )

        assertEquals(ImportedCounts(books = 1, quotes = 2), fixture.backup().merge(file))
        assertEquals("book", fixture.books.getBook("book")?.title)
        assertEquals("문장 1", fixture.quotes.observeQuote("1").first()?.quote?.text)
        assertEquals(listOf("2", "1", "9", "8"), fixture.texts(QUOTE_ORDER))

        assertEquals(ImportedCounts(books = 0, quotes = 0), fixture.backup().merge(file))
        assertEquals(listOf("2", "1", "9", "8"), fixture.texts(QUOTE_ORDER))
    }

    @Test
    fun manyQuotes_areAllImportedInOrder() = runBlocking<Unit> {
        val fixture = createBookFixture()
        val quotes = List(1_201) { index -> sampleQuote("q${1_200 - index}", "book") }

        val file = backupOf(listOf(sampleBook("book")), quotes)

        assertEquals(1_201, fixture.backup().merge(file).quotes)
        assertEquals(0, fixture.backup().merge(file).quotes)
        assertEquals(quotes.map(BackupQuote::id), fixture.texts(QUOTE_ORDER))
    }

    @Test
    fun restoredQuote_survivesTheOldTimerAndTheOldConfirm() = runBlocking<Unit> {
        val fixture = createBookFixture("timer", "confirm")
        fixture.quotes.deleteQuote("timer", undoWindow = Duration.ZERO)
        val deletionId = fixture.deleteAndGetId("confirm", undoWindow = 1.days)
        val file = backupOf(
            books = listOf(sampleBook("book")),
            quotes = listOf(
                sampleQuote("timer", "book").copy(text = "파일의 글"),
                sampleQuote("confirm", "book"),
            ),
        )

        assertEquals(ImportedCounts(books = 0, quotes = 2), fixture.backup().merge(file))
        fixture.confirmAndWait("confirm", deletionId)
        delay(PURGE_MARGIN + 1.seconds)

        assertEquals(2, fixture.quotes.observeQuoteCount().first())
        assertEquals("문장 timer", fixture.quotes.observeQuote("timer").first()?.quote?.text)
    }

    @Test
    fun failureInTheMiddle_leavesEveryRecordAsItWas() = runBlocking<Unit> {
        val fixture = createBookFixture("deleted")
        fixture.deleteAndGetId("deleted")
        // 검사를 거치지 않아 마지막 문장의 책이 없다.
        val file = backupOf(
            books = listOf(sampleBook("new")),
            quotes = listOf(
                sampleQuote("deleted", "book"),
                sampleQuote("added", "new"),
                sampleQuote("orphan", "missing"),
            ),
        )

        assertThrows(Exception::class.java) {
            runBlocking { fixture.backup().merge(file) }
        }

        assertEquals(listOf("book"), fixture.texts("SELECT id FROM Book"))
        assertEquals(listOf("deleted"), fixture.texts(QUOTE_ORDER))
        assertEquals(0, fixture.quotes.observeQuoteCount().first())
        assertTrue(fixture.quotes.restoreQuote("deleted"))
    }

    @Test
    fun dailyQuote_followsTheDevicePickFirstThenTheFile() = runBlocking<Unit> {
        val file = backupOf(
            books = listOf(sampleBook("book")),
            quotes = listOf(sampleQuote("file1", "book"), sampleQuote("file2", "book")),
            dailyPicks = listOf(BackupDailyPick(today, "file2")),
        )

        val picked = createBookFixture("device")
        assertEquals("device", picked.dailyQuoteId())
        picked.backup().merge(file)
        assertEquals("device", picked.dailyQuoteId())

        val notPicked = createBookFixture("device")
        notPicked.backup().merge(file)
        assertEquals("file2", notPicked.dailyQuoteId())

        // 어느 쪽에도 없으면 평소처럼 고른다. 파일의 문장이 오늘 전에 저장됐다.
        val nowhere = createBookFixture("device")
        nowhere.backup().merge(file.copy(dailyPicks = emptyList()))
        assertEquals("file1", nowhere.dailyQuoteId())
    }

    @Test
    fun dailyQuote_waitingForDeletionComesBackWithTheImport() = runBlocking<Unit> {
        val fixture = createBookFixture("1", "2")
        assertEquals("1", fixture.dailyQuoteId())
        fixture.deleteAndGetId("1")
        assertEquals("2", fixture.dailyQuoteId())

        fixture.backup().merge(
            backupOf(
                books = listOf(sampleBook("book")),
                quotes = listOf(sampleQuote("1", "book"), sampleQuote("2", "book")),
                dailyPicks = listOf(BackupDailyPick(today, "2")),
            ),
        )

        assertEquals("1", fixture.dailyQuoteId())
    }

    @Test
    fun dailyPicksAfterTomorrow_areNotImported() = runBlocking<Unit> {
        val fixture = createBookFixture("1")
        val picks = listOf("2026-12-24", "2026-12-25").map { date -> BackupDailyPick(date, "1") }

        fixture.backup().merge(
            backupOf(listOf(sampleBook("book")), listOf(sampleQuote("1", "book")), picks),
        )

        assertEquals(listOf("2026-12-24"), fixture.texts("SELECT date FROM DailyPick"))
    }

    @Test
    fun totalCountsOverTheLimit_rollBackTheImport() = runBlocking<Unit> {
        val fixture = RecordTestFixture()
        val firstDate = LocalDate.of(1900, 1, 1)
        val full = backupOf(
            books = List(MAX_BOOKS) { index -> sampleBook("b$index") },
            quotes = List(MAX_QUOTES) { index -> sampleQuote("q$index", "b0") },
            dailyPicks = List(MAX_DAILY_PICKS) { index ->
                BackupDailyPick(firstDate.plusDays(index.toLong()).toString(), "q0")
            },
        )
        val imported = fixture.backup().merge(full)
        assertEquals(ImportedCounts(MAX_BOOKS, MAX_QUOTES), imported)

        listOf(
            backupOf(books = listOf(sampleBook("more"))),
            backupOf(full.books.take(1), listOf(sampleQuote("more", "b0"))),
            backupOf(
                full.books.take(1),
                full.quotes.take(1),
                listOf(BackupDailyPick("2026-12-23", "q0")),
            ),
        ).forEach { file ->
            assertThrows(IllegalStateException::class.java) {
                runBlocking { fixture.backup().merge(file) }
            }
        }

        val counts = listOf("Book", "Quote", "DailyPick")
            .flatMap { table -> fixture.numbers("SELECT COUNT(*) FROM $table") }
        assertEquals(listOf(MAX_BOOKS, MAX_QUOTES, MAX_DAILY_PICKS).map(Int::toLong), counts)
    }

    @Test
    fun cancelledImport_stillAddsEverything() = runBlocking<Unit> {
        val fixture = createBookFixture()
        val canStart = CompletableDeferred<Unit>()
        // 앞선 일이 끝나기를 기다리는 동안 화면이 사라진 것과 같다.
        val earlierWork = launch(start = CoroutineStart.UNDISPATCHED) {
            fixture.quoteDeletions.inOrder { canStart.await() }
        }
        val import = launch(start = CoroutineStart.UNDISPATCHED) {
            fixture.backup().merge(
                backupOf(listOf(sampleBook("book")), listOf(sampleQuote("1", "book"))),
            )
        }

        import.cancelAndJoin()
        assertEquals(0, fixture.quotes.observeQuoteCount().first())
        canStart.complete(Unit)
        earlierWork.join()

        withTimeout(10.seconds) { fixture.quotes.observeQuoteCount().first { it == 1 } }
    }

    @Test
    fun deletionsConfirmsAndImportsTogether_neverBlockEachOther() = runBlocking<Unit> {
        val fixture = createBookFixture("1", "2")
        val file = backupOf(
            books = listOf(sampleBook("book")),
            quotes = listOf(sampleQuote("1", "book"), sampleQuote("2", "book")),
        )

        withTimeout(60.seconds) {
            repeat(50) {
                listOf(
                    launch(Dispatchers.Default) { fixture.backup().merge(file) },
                    launch(Dispatchers.Default) { fixture.deleteAndConfirm("1") },
                    launch(Dispatchers.Default) { fixture.backup().merge(file) },
                    launch(Dispatchers.Default) { fixture.deleteAndConfirm("2") },
                ).joinAll()
            }
            fixture.backup().merge(file)
        }

        assertEquals(2, fixture.quotes.observeQuoteCount().first())
    }

    /** 커서 창보다 큰 행은 읽을 때 예외가 난다. 글 칸 상한을 거치지 않고 행 크기의 상한까지 채운 행을 앱이 읽는 모양대로 읽어 본다. */
    @Test
    fun rowsAtTheTextLimit_canBeRead() = runBlocking<Unit> {
        val book = fullBook().copy(id = "b".repeat(200), coverUrl = null)
        val bookTextBytes = with(book) {
            listOfNotNull(
                id, title, author, publisher, isbn13, description, source, coverColor, status,
                startDate, endDate, review,
            )
        }.sumOf { it.toByteArray().size }
        val quoteRoom = MAX_ROW_TEXT_BYTES - 1 - book.id.length
        val file = backupOf(
            books = listOf(
                book.copy(review = book.review + "a".repeat(MAX_ROW_TEXT_BYTES - bookTextBytes)),
            ),
            quotes = listOf(
                sampleQuote("1", book.id).copy(text = "a".repeat(quoteRoom)),
                sampleQuote("2", book.id).copy(text = "가".repeat(quoteRoom / 3)),
                // 짝이 없는 서로게이트는 저장할 때 길이가 달라진다.
                sampleQuote("3", book.id).copy(text = "\uD800".repeat(quoteRoom / 3)),
            ),
        )
        val fixture = RecordTestFixture()

        fixture.backup().merge(file)

        val quotes = fixture.quotes.observeQuotes().first()
        assertEquals(3, quotes.size)
        assertEquals(quoteRoom, quotes.single { it.quote.id == "1" }.quote.text.length)
        val storedBook = fixture.books.observeBooks().first().single().book
        assertEquals(file.books.single().review, storedBook.review)
        assertEquals("1", fixture.dailyQuoteId())
        assertEquals(3, fixture.backup().read().quotes.size)
    }

    /** 상한이 필요한 까닭이다. 상한이 없으면 이런 행이 저장된 뒤 앱을 켤 때마다 종료된다. */
    @Test
    fun rowOverTheCursorWindow_cannotBeRead() = runBlocking<Unit> {
        val fixture = createBookFixture()
        val file = backupOf(
            books = listOf(sampleBook("book")),
            quotes = listOf(
                sampleQuote("1", "book").copy(text = "a".repeat(MAX_ROW_TEXT_BYTES + 4 * 1024)),
            ),
        )
        assertNull(file.checkedOrNull())
        fixture.backup().merge(file)

        assertThrows(SQLiteBlobTooBigException::class.java) {
            runBlocking { fixture.quotes.observeQuotes().first() }
        }
    }

    // 다른 일이 먼저 되살리거나 지웠으면 지울 것이 없을 수 있다.
    private suspend fun RecordTestFixture.deleteAndConfirm(quoteId: String) {
        val deleted = quotes.deleteQuote(quoteId, undoWindow = 1.days)
        if (deleted is DeleteQuoteResult.Deleted) confirmAndWait(quoteId, deleted.deletionId)
    }

    private fun RecordTestFixture.backup() = BackupRecords(database, quoteDeletions, time)

    private companion object {
        const val QUOTE_ORDER = "SELECT id FROM Quote ORDER BY savedOrder"
        const val DAILY_PICKS = "SELECT date || quoteId FROM DailyPick ORDER BY date"
    }
}
