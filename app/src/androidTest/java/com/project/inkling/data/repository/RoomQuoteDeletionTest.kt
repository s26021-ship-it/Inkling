package com.project.inkling.data.repository

import androidx.room.InvalidationTracker
import com.project.inkling.data.db.BookDao
import com.project.inkling.data.db.DailyPickDao
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.db.QuoteDao
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 저장소의 시각은 멈춰 있고, 타이머는 실제 시간으로 흐른다. */
class RoomQuoteDeletionTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    @Test
    fun deletedQuote_disappearsAtOnceAndCanBeRestoredAsItWas() = runBlocking<Unit> {
        val fixture = createBookFixture()
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("1", page = 1, thought = "생각")))
        val quoteBefore = fixture.quotes.observeQuote("1").first()

        assertTrue(fixture.quotes.deleteQuote("1") is DeleteQuoteResult.Deleted)
        assertNull(fixture.quotes.observeQuote("1").first())
        assertTrue(fixture.quotes.observeQuotes().first().isEmpty())
        assertEquals(0, fixture.quotes.observeQuoteCount().first())

        assertTrue(fixture.quotes.restoreQuote("1"))
        assertEquals(quoteBefore, fixture.quotes.observeQuote("1").first())
        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun quote_isPurgedOnlyAfterTheMargin() = runBlocking<Unit> {
        val fixture = createBookFixture("1")

        fixture.quotes.deleteQuote("1", undoWindow = Duration.ZERO)
        delay(1.seconds)
        assertEquals(1, fixture.storedQuoteCount())
        assertEquals(1, fixture.activeJobCount())

        fixture.awaitNoJobs()
        assertEquals(0, fixture.storedQuoteCount())
    }

    @Test
    fun restoredQuote_isNotPurgedByTheOldTimer() = runBlocking<Unit> {
        val fixture = createBookFixture("1")

        fixture.quotes.deleteQuote("1", undoWindow = Duration.ZERO)
        fixture.quotes.restoreQuote("1")
        fixture.quotes.deleteQuote("1", undoWindow = 1.hours)
        delay(PURGE_MARGIN + 1.seconds)

        assertTrue(fixture.quotes.restoreQuote("1"))
        fixture.awaitNoJobs()
    }

    @Test
    fun infiniteUndoWindow_waitsForConfirm() = runBlocking<Unit> {
        val fixture = createBookFixture("1")

        val deletionId = fixture.deleteAndGetId("1")
        fixture.awaitNoJobs()
        assertEquals(1, fixture.storedQuoteCount())
        fixture.confirmAndWait("1", deletionId)

        assertFalse(fixture.quotes.restoreQuote("1"))
        assertEquals(0, fixture.storedQuoteCount())
    }

    @Test
    fun deletionIdsAtTheSameTime_areDifferentAndOldOnesAreIgnored() = runBlocking<Unit> {
        val fixture = createBookFixture("1")

        val firstId = fixture.deleteAndGetId("1")
        fixture.quotes.restoreQuote("1")
        val secondId = fixture.deleteAndGetId("1")
        fixture.confirmAndWait("1", firstId)
        assertTrue(secondId > firstId)
        assertTrue(fixture.quotes.restoreQuote("1"))

        // 시계가 뒤로 가도 앞 번호와 겹치지 않는다.
        fixture.time.instant = fixture.time.instant.minusSeconds(3_600)
        assertTrue(fixture.deleteAndGetId("1") > secondId)
    }

    @Test
    fun deletingTwice_isNotFoundAndKeepsTheFirstDeletion() = runBlocking<Unit> {
        val fixture = createBookFixture("1")
        val deletionId = fixture.deleteAndGetId("1")

        assertEquals(DeleteQuoteResult.NotFound, fixture.quotes.deleteQuote("1", 1.days))

        fixture.awaitNoJobs()
        fixture.confirmAndWait("1", deletionId)
        assertEquals(0, fixture.storedQuoteCount())
    }

    @Test
    fun deletingBookOrAllRecords_cancelsTimers() = runBlocking<Unit> {
        val fixture = createBookFixture("1")
        fixture.quotes.deleteQuote("1", undoWindow = 1.hours)
        assertEquals(1, fixture.activeJobCount())
        fixture.books.deleteBook("book")
        fixture.awaitNoJobs()

        fixture.books.addBook(sampleNewBook("book"))
        fixture.addQuotes("1")
        fixture.quotes.deleteQuote("1", undoWindow = 1.hours)
        fixture.records.clearAllRecords()
        fixture.awaitNoJobs()
    }

    @Test
    fun confirmThenDelete_runsInTheOrderCalled() = runBlocking<Unit> {
        repeat(50) { round ->
            val fixture = createBookFixture("1", "2", "3")
            assertEquals("1", fixture.dailyQuoteId())
            val firstId = fixture.deleteAndGetId("1")

            fixture.quotes.confirmDelete("1", firstId)
            fixture.quotes.deleteQuote("2", undoWindow = Duration.INFINITE)
            assertTrue(fixture.quotes.restoreQuote("2"))

            assertEquals("round $round", "2", fixture.dailyQuoteId())
            assertEquals(2, fixture.storedQuoteCount())
            fixture.close()
        }
    }

    @Test
    fun callerCancelledAfterTheCommit_leavesNothingPending() = runBlocking<Unit> {
        listOf(Duration.INFINITE, 1.hours).forEach { undoWindow ->
            val fixture = createBookFixture("1")
            val screen = HeldDispatcher()
            val caller = CoroutineScope(screen).launch {
                fixture.quotes.deleteQuote("1", undoWindow)
            }
            screen.runNext()
            // 숨긴 결과가 화면으로 돌아오는 길에 있을 때 화면이 사라진다.
            fixture.quotes.observeQuote("1").first { it == null }
            screen.awaitNext()
            caller.cancel()
            screen.runNext()
            caller.join()

            fixture.awaitNoJobs()
            assertEquals(0, fixture.storedQuoteCount())
        }
    }

    @Test
    fun callerCancelledDuringTheDelete_leavesNothingPending() = runBlocking<Unit> {
        repeat(20) {
            val fixture = createBookFixture("1")
            val caller = launch(start = CoroutineStart.UNDISPATCHED) {
                fixture.quotes.deleteQuote("1", Duration.INFINITE)
            }
            caller.cancel()
            caller.join()

            fixture.awaitNoJobs()
            assertEquals(0, fixture.storedQuoteCount())
            fixture.close()
        }
    }

    @Test
    fun callerCancelledDuringTheRestore_stillRestores() = runBlocking<Unit> {
        repeat(20) {
            val fixture = createBookFixture("1")
            fixture.deleteAndGetId("1")
            val caller = launch(start = CoroutineStart.UNDISPATCHED) {
                fixture.quotes.restoreQuote("1")
            }
            caller.cancel()
            caller.join()

            withTimeout(10.seconds) { fixture.quotes.observeQuote("1").first { it != null } }
            fixture.close()
        }
    }

    @Test
    fun failedPurge_doesNotCrashAndIsFinishedLater() = runBlocking<Unit> {
        val fixture = createBookFixture("1")
        val deletionId = fixture.deleteAndGetId("1")
        val writable = fixture.database.openHelper.writableDatabase
        writable.execSQL(
            "CREATE TRIGGER refuse BEFORE DELETE ON Quote BEGIN SELECT RAISE(ABORT, 'no'); END",
        )

        fixture.confirmAndWait("1", deletionId)
        assertEquals(1, fixture.storedQuoteCount())
        writable.execSQL("DROP TRIGGER refuse")
        fixture.confirmAndWait("1", deletionId)

        assertEquals(0, fixture.storedQuoteCount())
    }

    /** SQLite가 던지는 예외가 아니어도 확정과 타이머가 앱을 멈추지 않는다. */
    @Test
    fun unexpectedPurgeFailure_doesNotCrash() = runBlocking<Unit> {
        val fixture = createBookFixture()
        val brokenDao = BrokenPurgeDao(fixture.database.quoteDao())
        val deletions = QuoteDeletions(BrokenDatabase(brokenDao), fixture.applicationScope)
        val crashes = CopyOnWriteArrayList<Throwable>()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, crash -> crashes += crash }
        try {
            deletions.confirm("1", deletionId = 1)
            deletions.schedulePurge("2", deletionId = 2, delayDuration = Duration.ZERO)
            fixture.awaitNoJobs()
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        }

        assertEquals(setOf("1", "2"), brokenDao.requestedIds.toSet())
        assertEquals(emptyList<Throwable>(), crashes.toList())
    }

    private fun RecordTestFixture.storedQuoteCount(): Int {
        return numbers("SELECT COUNT(*) FROM Quote").single()!!.toInt()
    }

    private fun RecordTestFixture.activeJobCount(): Int {
        return applicationScope.coroutineContext.job.children.count { it.isActive }
    }

    private suspend fun RecordTestFixture.awaitNoJobs() = withContext(Dispatchers.Default) {
        withTimeout(10.seconds) { while (activeJobCount() > 0) delay(5) }
    }

    private class BrokenPurgeDao(private val quoteDao: QuoteDao) : QuoteDao by quoteDao {
        val requestedIds = CopyOnWriteArrayList<String>()

        override suspend fun purge(quoteId: String, deletionId: Long): Int {
            requestedIds += quoteId
            error("DB를 쓸 수 없다")
        }
    }

    private class BrokenDatabase(private val brokenDao: QuoteDao) : InklingDatabase() {
        override fun bookDao(): BookDao = error("쓰지 않는다")

        override fun quoteDao(): QuoteDao = brokenDao

        override fun dailyPickDao(): DailyPickDao = error("쓰지 않는다")

        override fun clearAllTables() = error("쓰지 않는다")

        override fun createInvalidationTracker(): InvalidationTracker = error("쓰지 않는다")
    }

    /** 화면 스레드가 다음 일을 언제 할지 테스트가 정한다. */
    private class HeldDispatcher : CoroutineDispatcher() {
        private val blocks = LinkedBlockingQueue<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            blocks.add(block)
        }

        fun runNext() = checkNotNull(blocks.poll(10, TimeUnit.SECONDS)).run()

        fun awaitNext() {
            repeat(2_000) {
                if (blocks.isNotEmpty()) return
                Thread.sleep(5)
            }
            error("결과가 돌아오지 않는다")
        }
    }
}
