package com.project.inkling.data.repository

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 저장소의 시각은 모든 테스트에서 멈춰 있다. 타이머만 가상 시간으로 흐른다.
@OptIn(ExperimentalCoroutinesApi::class)
class QuoteDeletionTest {
    @Test
    fun deletedQuote_disappearsAtOnceAndCanBeRestoredAsItWas() = runTest {
        val fixture = createFixture()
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
    fun quote_isPurgedAfterUndoWindowAndMargin() = runTest {
        val fixture = createFixture()

        fixture.quotes.deleteQuote("1", undoWindow = 5.seconds)
        advanceTimeBy(7.seconds - 1.milliseconds)
        runCurrent()
        assertTrue(fixture.quotes.restoreQuote("1"))

        fixture.quotes.deleteQuote("1", undoWindow = 5.seconds)
        advanceTimeBy(7.seconds)
        runCurrent()
        assertFalse(fixture.quotes.restoreQuote("1"))
        assertEquals(0, activeTimerCount())
    }

    @Test
    fun deletingAgainAfterRestore_startsANewUndoWindow() = runTest {
        val fixture = createFixture()

        fixture.quotes.deleteQuote("1", undoWindow = 5.seconds)
        advanceTimeBy(4.seconds)
        fixture.quotes.restoreQuote("1")
        assertEquals(0, activeTimerCount())
        fixture.quotes.deleteQuote("1", undoWindow = 5.seconds)

        // 첫 삭제의 타이머가 남아 있었다면 이때 지워진다.
        advanceTimeBy(6.seconds)
        runCurrent()
        assertTrue(fixture.quotes.restoreQuote("1"))

        advanceTimeBy(1.days)
        runCurrent()
        assertEquals(1, fixture.quotes.observeQuoteCount().first())
    }

    @Test
    fun staleTimer_doesNotPurgeALaterDeletion() = runTest {
        val recordStore = InMemoryRecordStore(
            initialRecordsProvider = object : InitialRecordsProvider {
                override fun createInitialRecords() = InitialRecords()
            },
            applicationScope = backgroundScope,
        )
        val time = FakeCurrentTime()
        val quotes = InMemoryQuoteRepository(recordStore, time)
        InMemoryBookRepository(recordStore, time).addBook(sampleNewBook("book"))
        quotes.addQuotes("book", listOf(sampleNewQuote("1")))
        quotes.deleteQuote("1", undoWindow = Duration.INFINITE)

        // 취소가 늦어 앞선 삭제의 타이머가 그대로 끝나는 경우다.
        val staleToken = recordStore.currentState.quotes.getValue("1").deletionToken!! - 1
        recordStore.schedulePurge("1", staleToken, Duration.ZERO)
        runCurrent()

        assertTrue(quotes.restoreQuote("1"))
    }

    @Test
    fun infiniteUndoWindow_waitsForConfirm() = runTest {
        val fixture = createFixture()

        fixture.quotes.deleteQuote("1", undoWindow = Duration.INFINITE)
        assertEquals(0, activeTimerCount())
        advanceTimeBy(365.days)
        assertTrue(fixture.quotes.restoreQuote("1"))

        val deletionId = fixture.deleteAndGetId(undoWindow = Duration.INFINITE)
        fixture.quotes.confirmDelete("1", deletionId)
        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun confirmDelete_endsTimerAndIgnoresRestoredQuote() = runTest {
        val fixture = createFixture()

        val restoredDeletionId = fixture.deleteAndGetId()
        fixture.quotes.restoreQuote("1")
        fixture.quotes.confirmDelete("1", restoredDeletionId)
        assertEquals(1, fixture.quotes.observeQuoteCount().first())

        fixture.quotes.confirmDelete("1", fixture.deleteAndGetId())
        assertFalse(fixture.quotes.restoreQuote("1"))
        assertEquals(0, activeTimerCount())
    }

    @Test
    fun confirmDelete_ofAnEarlierDeletionKeepsTheLaterOneRestorable() = runTest {
        val fixture = createFixture()

        val earlierDeletionId = fixture.deleteAndGetId(undoWindow = Duration.INFINITE)
        fixture.quotes.restoreQuote("1")
        fixture.quotes.deleteQuote("1", undoWindow = 5.seconds)
        fixture.quotes.confirmDelete("1", earlierDeletionId)

        assertEquals(1, activeTimerCount())
        assertTrue(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun confirmDelete_worksAfterTheScreenScopeIsCancelled() = runTest {
        val fixture = createFixture()
        val screenScope = CoroutineScope(coroutineContext + Job())
        val deletion = screenScope.async { fixture.deleteAndGetId(undoWindow = Duration.INFINITE) }
        val deletionId = deletion.await()

        screenScope.cancel()
        fixture.quotes.confirmDelete("1", deletionId)

        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun deletingTwice_keepsTheFirstUndoWindow() = runTest {
        val fixture = createFixture()

        fixture.quotes.deleteQuote("1", undoWindow = 5.seconds)
        val secondResult = fixture.quotes.deleteQuote("1", undoWindow = 60.seconds)
        assertEquals(DeleteQuoteResult.NotFound, secondResult)
        advanceTimeBy(7.seconds)
        runCurrent()

        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun deletingBookOrAllRecords_cancelsTimers() = runTest {
        val fixture = createFixture()

        fixture.quotes.deleteQuote("1")
        assertEquals(1, activeTimerCount())
        fixture.books.deleteBook("book")
        assertEquals(0, activeTimerCount())

        fixture.books.addBook(sampleNewBook("book"))
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("1")))
        fixture.quotes.deleteQuote("1")
        fixture.records.clearAllRecords()
        assertEquals(0, activeTimerCount())
    }

    private suspend fun TestScope.createFixture(): RecordTestFixture {
        return RecordTestFixture(applicationScope = backgroundScope).also { fixture ->
            fixture.books.addBook(sampleNewBook("book"))
            fixture.quotes.addQuotes("book", listOf(sampleNewQuote("1", page = 1, thought = "생각")))
        }
    }

    private suspend fun RecordTestFixture.deleteAndGetId(
        undoWindow: Duration = QuoteRepository.DEFAULT_UNDO_WINDOW,
    ): Long {
        return (quotes.deleteQuote("1", undoWindow) as DeleteQuoteResult.Deleted).deletionId
    }

    private fun TestScope.activeTimerCount(): Int {
        runCurrent()
        return backgroundScope.coroutineContext.job.children.count(Job::isActive)
    }
}
