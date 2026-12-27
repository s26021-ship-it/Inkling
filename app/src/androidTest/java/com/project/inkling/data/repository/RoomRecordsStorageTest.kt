package com.project.inkling.data.repository

import android.database.SQLException
import android.database.sqlite.SQLiteDatabase
import com.project.inkling.data.sample.SampleRecordsProvider
import com.project.inkling.domain.BookInfo
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.DailyPick
import com.project.inkling.domain.ReadingStatus
import java.time.Instant
import java.time.LocalDate
import java.util.Collections
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** 파일에 남는지, 외래 키와 트랜잭션이 기록을 지키는지 본다. */
class RoomRecordsStorageTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    @Before
    @After
    fun deleteFiles() {
        deleteDatabaseFile(FILE_NAME)
        deleteDatabaseFile(COPY_NAME)
    }

    @Test
    fun everyColumn_survivesReopening() = runBlocking<Unit> {
        val provider = SampleRecordsProvider(FakeCurrentTime())
        val records = provider.createInitialRecords()
        val fullBook = records.books.first { it.review != null }.copy(
            isbn13 = "9788937460449",
            coverUrl = "https://example.com/cover.jpg",
            coverFile = "cover.jpg",
        )
        val books = listOf(fullBook) + records.books.filter { it.id != fullBook.id }
        openFile(FixedRecordsProvider(records.copy(books = books))).use { fixture ->
            assertEquals(records.books.size, fixture.books.observeBookCount().first())
        }

        openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
            books.forEach { book -> assertEquals(book, fixture.books.getBook(book.id)) }
            records.quotes.forEach { quote ->
                assertEquals(quote, fixture.quotes.observeQuote(quote.id).first()?.quote)
            }
            assertEquals(records.dailyPicks.single().quoteId, fixture.dailyQuoteId())
        }
    }

    @Test
    fun initialRecords_areAddedOnlyWhenTheFileIsCreated() = runBlocking<Unit> {
        val provider = FixedRecordsProvider(
            SampleRecordsProvider(FakeCurrentTime()).createInitialRecords(),
        )
        openFile(provider).use { fixture ->
            assertEquals(7, fixture.books.observeBookCount().first())
            assertTrue(fixture.texts("PRAGMA foreign_key_check").isEmpty())
            assertEquals(listOf(1L), fixture.numbers("PRAGMA foreign_keys"))
            fixture.records.clearAllRecords()
        }

        openFile(provider).use { fixture ->
            assertEquals(0, fixture.books.observeBookCount().first())
            assertEquals(0, fixture.quotes.observeQuoteCount().first())
        }
        assertEquals(1, provider.createdCount)
    }

    @Test
    fun reopening_removesOnlyPendingQuotesAndTheirPicks() = runBlocking<Unit> {
        val today = LocalDate.of(2026, 12, 23)
        val quotes = listOf("pending", "kept").map { id ->
            sampleNewQuote(id).toQuote("book", Instant.parse("2026-12-01T00:00:00Z"))
        }
        val provider = FixedRecordsProvider(
            InitialRecords(
                books = listOf(sampleNewBook("book").toBook(Instant.EPOCH)),
                quotes = quotes,
                dailyPicks = listOf(
                    DailyPick(today, "pending"),
                    DailyPick(today.minusDays(1), "kept"),
                    DailyPick(today.minusDays(2), "pending"),
                ),
            ),
        )
        openFile(provider).use { fixture -> fixture.deleteAndGetId("pending") }

        openFile(provider).use { fixture ->
            assertEquals(listOf("kept"), fixture.texts("SELECT id FROM Quote"))
            assertEquals(listOf("2026-12-22"), fixture.texts("SELECT date FROM DailyPick"))
        }
    }

    @Test
    fun changingABook_keepsItsQuotesAndPicks() = runBlocking<Unit> {
        val fixture = createBookFixture("1", "2")
        assertEquals("1", fixture.dailyQuoteId())

        fixture.books.updateBookInfo("book", BookInfo("제목", "저자", null, null, null, CoverColor(1)))
        fixture.books.changeReadingStatus("book", ReadingStatus.FINISHED)
        fixture.books.saveReview("book", ReadingStatus.FINISHED, 9, null, null, "감상")
        fixture.books.addBook(sampleNewBook("book", title = "덮으면 안 됨"))
        fixture.quotes.updateQuote("1", "book", "고친 문장", page = 1, thought = null)

        assertEquals("제목", fixture.books.getBook("book")?.title)
        assertEquals(2, fixture.quotes.observeQuoteCount().first())
        assertEquals(listOf("1"), fixture.texts("SELECT quoteId FROM DailyPick"))
    }

    @Test
    fun failureWhileSaving_savesNothing() = runBlocking<Unit> {
        val fixture = createBookFixture()
        fixture.database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER refuse BEFORE INSERT ON Quote WHEN NEW.id = '3' " +
                "BEGIN SELECT RAISE(ABORT, 'no'); END",
        )

        try {
            fixture.addQuotes("1", "2", "3")
            fail("저장이 실패해야 한다")
        } catch (_: SQLException) {
            // 부른 쪽에 그대로 전한다.
        }

        assertEquals(0, fixture.quotes.observeQuoteCount().first())
    }

    @Test
    fun savedOrder_continuesAndManyQuotesFitInOneSave() = runBlocking<Unit> {
        val fixture = createBookFixture()
        val quoteIds = (1..1_200).map { "q$it" }.reversed()

        fixture.addQuotes(*quoteIds.toTypedArray())
        fixture.addQuotes("last")

        assertEquals(
            1_200L,
            fixture.numbers("SELECT savedOrder FROM Quote WHERE id = 'last'").single(),
        )
        assertEquals(quoteIds + "last", fixture.quotes.observeQuotes().first().map { it.quote.id })
        assertEquals(
            AddQuotesResult.Added(0),
            fixture.quotes.addQuotes("book", quoteIds.map { sampleNewQuote(it) }),
        )
    }

    @Test
    fun deletingABook_removesOnlyItsRecordsAndUpdatesObservers() = runBlocking<Unit> {
        val fixture = createBookFixture("1")
        fixture.books.addBook(sampleNewBook("other"))
        fixture.quotes.addQuotes("other", listOf(sampleNewQuote("9")))
        assertEquals("1", fixture.dailyQuoteId())
        val replaced = async { fixture.quotes.observeDailyQuote().first { it.quoteId == "9" } }
        val counted = async { fixture.quotes.observeQuoteCount().first { it == 1 } }

        fixture.books.deleteBook("book")

        withTimeout(10.seconds) { listOf(replaced, counted).awaitAll() }
        assertEquals(listOf("9"), fixture.texts("SELECT id FROM Quote"))
        assertEquals(listOf("9"), fixture.texts("SELECT quoteId FROM DailyPick"))

        fixture.records.clearAllRecords()
        listOf("Book", "Quote", "DailyPick").forEach { table ->
            assertEquals(table, 0L, fixture.numbers("SELECT COUNT(*) FROM $table").single())
        }
    }

    @Test
    fun deletingABookOrAllRecords_leavesNoTextInTheFiles() = runBlocking<Unit> {
        val deletions = listOf<suspend RecordTestFixture.() -> Unit>(
            { books.deleteBook("book") },
            { records.clearAllRecords() },
        )
        deletions.forEach { delete ->
            openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
                fixture.addMarkedQuote()

                fixture.delete()

                assertFalse(isTextInFiles(FILE_NAME, MARKER))
                assertEquals(0, fixture.quotes.observeQuoteCount().first())
            }
        }
    }

    @Test
    fun confirmingAQuote_leavesNoTextInTheFiles() = runBlocking<Unit> {
        openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
            fixture.addMarkedQuote()

            fixture.quotes.confirmDelete("marked", fixture.deleteAndGetId("marked"))

            awaitMarkerErased()
        }
    }

    @Test
    fun expiredUndoWindow_leavesNoTextInTheFiles() = runBlocking<Unit> {
        openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
            fixture.addMarkedQuote()

            fixture.quotes.deleteQuote("marked", undoWindow = Duration.ZERO)

            awaitMarkerErased()
        }
    }

    @Test
    fun callerCancelledWhileDeleting_stillErasesTheFiles() = runBlocking<Unit> {
        openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
            fixture.addMarkedQuote()

            val caller = launch(start = CoroutineStart.UNDISPATCHED) {
                fixture.records.clearAllRecords()
            }
            caller.cancel()
            caller.join()

            awaitMarkerErased()
        }
    }

    @Test
    fun reopeningWithAPendingQuote_leavesNoTextInTheFiles() = runBlocking<Unit> {
        openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
            fixture.addMarkedQuote()
            fixture.deleteAndGetId("marked")
        }
        assertTrue(isTextInFiles(FILE_NAME, MARKER))

        openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
            assertEquals(listOf(0L), fixture.numbers("SELECT COUNT(*) FROM Quote"))
            assertFalse(isTextInFiles(FILE_NAME, MARKER))
        }
    }

    /** 닫으면 SQLite가 스스로 WAL을 비우므로, 열려 있는 파일을 옮겨 비우기 전에 끝난 앱을 흉내 낸다. */
    @Test
    fun reopeningAfterStoppingBeforeTheCheckpoint_leavesNoTextInTheFiles() = runBlocking<Unit> {
        openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
            fixture.addMarkedQuote()
            fixture.database.openHelper.writableDatabase.execSQL("DELETE FROM Quote")
            copyDatabaseFiles(FILE_NAME, COPY_NAME)
        }
        assertTrue(isTextInFiles(COPY_NAME, MARKER))

        openFile(FixedRecordsProvider(InitialRecords()), COPY_NAME).use { fixture ->
            // 책은 남고 문장은 이미 지워져 있어, 열 때 새로 지울 문장이 없다.
            assertEquals(listOf(1L), fixture.numbers("SELECT COUNT(*) FROM Book"))
            assertEquals(listOf(0L), fixture.numbers("SELECT COUNT(*) FROM Quote"))
            assertFalse(isTextInFiles(COPY_NAME, MARKER))
        }
    }

    /** 다른 연결이 옛 내용을 읽는 중이면 WAL을 다 비울 수 없다. 그래도 삭제는 성공한다. */
    @Test
    fun checkpointBlockedByAReader_stillDeletes() = runBlocking<Unit> {
        openFile(FixedRecordsProvider(InitialRecords())).use { fixture ->
            fixture.addMarkedQuote()
            val path = checkNotNull(fixture.database.openHelper.writableDatabase.path)
            SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY).use { reader ->
                // Android는 BEGIN을 쓰기 잠금으로 바꾼다. SAVEPOINT는 읽던 시점만 붙잡는다.
                reader.execSQL("SAVEPOINT reading")
                reader.rawQuery("SELECT COUNT(*) FROM Quote", null).use { it.moveToFirst() }

                assertEquals(DeleteResult.Deleted, fixture.books.deleteBook("book"))

                // 읽는 연결에 막혀 정말 비우지 못했다.
                assertTrue(isTextInFiles(FILE_NAME, MARKER))
                assertEquals(0, fixture.quotes.observeQuoteCount().first())
            }
            // 읽기가 끝난 뒤의 삭제가 남은 것까지 비운다.
            fixture.records.clearAllRecords()
            assertFalse(isTextInFiles(FILE_NAME, MARKER))
        }
    }

    @Test
    fun callerCancelledWhileDeleting_stillDeletes() = runBlocking<Unit> {
        val deletions = listOf<suspend RecordTestFixture.() -> Unit>(
            { books.deleteBook("book") },
            { records.clearAllRecords() },
        )
        deletions.forEach { delete ->
            repeat(20) {
                val fixture = createBookFixture("1")
                val caller = launch(start = CoroutineStart.UNDISPATCHED) { fixture.delete() }
                caller.cancel()
                caller.join()

                withTimeout(10.seconds) { fixture.books.observeBookCount().first { it == 0 } }
                assertEquals(0, fixture.quotes.observeQuoteCount().first())
                fixture.close()
            }
        }
    }

    @Test
    fun lastSelectedBook_isForgottenWhenTheBookIsGone() = runBlocking<Unit> {
        val fixture = createBookFixture()
        assertEquals(UpdateResult.NotFound, fixture.settings.setLastSelectedBook("missing"))
        fixture.settings.setLastSelectedBook("book")
        assertEquals("book", fixture.settings.observeSettings().first().lastSelectedBookId)
        val forgotten = async {
            fixture.settings.observeSettings().first { it.lastSelectedBookId == null }
        }

        fixture.records.clearAllRecords()

        withTimeout(10.seconds) { forgotten.await() }
        assertNull(fixture.settings.observeSettings().first().lastSelectedBookId)
    }

    @Test
    fun settingsWithoutASelectedBook_doNotOpenTheDatabase() = runBlocking<Unit> {
        val fixture = RecordTestFixture()

        fixture.settings.observeSettings().first()

        assertEquals(false, fixture.database.isOpen)
    }

    @Test
    fun dailyQuote_isOneForEverySubscriberAndStopsEmitting() = runBlocking<Unit> {
        val fixture = createBookFixture("1", "2", "3")
        val shown = List(16) { Collections.synchronizedList(mutableListOf<String?>()) }
        shown.forEach { ids ->
            fixture.quotes.observeDailyQuote()
                .onEach { ids += it.quoteId }
                .launchIn(fixture.applicationScope)
        }
        withTimeout(10.seconds) { while (shown.any { it.isEmpty() }) delay(5) }
        delay(500)
        shown.forEach { ids -> assertEquals(listOf("1"), ids.toList()) }

        fixture.deleteAndGetId("1")
        withTimeout(10.seconds) { while (shown.any { it.size < 2 }) delay(5) }
        delay(500)
        shown.forEach { ids -> assertEquals(listOf("1", "2"), ids.toList()) }
        // 삭제를 기다리는 동안에는 기록을 바꾸지 않는다.
        assertEquals(listOf("1"), fixture.texts("SELECT quoteId FROM DailyPick"))
        fixture.quotes.restoreQuote("1")
        assertEquals("1", fixture.dailyQuoteId())
    }

    @Test
    fun observedDailyQuote_readsTheDateAgainWhenRecordsChange() = runBlocking<Unit> {
        val fixture = createBookFixture("1", "2")
        val shownStates = fixture.quotes.observeDailyQuote()
        assertEquals("1", shownStates.first().quoteId)

        fixture.time.advanceBy(1.days)

        // 하루가 지나기 전에 만든 Flow여도 다시 읽으면 새 날짜를 쓴다.
        assertEquals("2", shownStates.first().quoteId)
    }

    @Test
    fun titleSort_ignoresCaseLikeTheMemoryRepository() = runBlocking<Unit> {
        val fixture = RecordTestFixture()
        listOf("b", "A", "C", "가").forEach { title ->
            fixture.books.addBook(sampleNewBook(id = title, title = title))
        }

        assertEquals(
            listOf("A", "b", "C", "가"),
            fixture.books.observeBooks(sort = BookSort.TITLE).first().map { it.book.id },
        )
    }

    // 지우기 전에는 표식이 파일에 있어야, 지운 뒤에 없다는 확인이 뜻을 갖는다.
    private suspend fun RecordTestFixture.addMarkedQuote() {
        books.addBook(sampleNewBook("book"))
        quotes.addQuotes("book", listOf(sampleNewQuote("marked", thought = MARKER)))
        assertTrue(isTextInFiles(FILE_NAME, MARKER))
    }

    private suspend fun awaitMarkerErased() {
        withTimeout(10.seconds) { while (isTextInFiles(FILE_NAME, MARKER)) delay(20) }
    }

    private fun openFile(
        provider: InitialRecordsProvider,
        fileName: String = FILE_NAME,
    ): RecordTestFixture {
        return RecordTestFixture(database = fileDatabase(fileName, provider))
    }

    private inline fun RecordTestFixture.use(block: (RecordTestFixture) -> Unit) {
        try {
            block(this)
        } finally {
            close()
        }
    }

    private companion object {
        const val MARKER = "지운 뒤 남으면 안 되는 생각"
        const val FILE_NAME = "records-storage-test.db"
        const val COPY_NAME = "records-storage-copy-test.db"
    }
}
