package com.project.inkling.ui.navigation

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.project.inkling.data.repository.DeleteQuoteResult
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** DB처럼 저장소 호출이 바로 끝나지 않을 때 누른 순서와 되돌리기를 지키는지 본다. */
@OptIn(ExperimentalCoroutinesApi::class)
class DeletedQuoteOrderTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun confirmPendingDuringADelete_leavesNoToastAndNoUndo() = runTest(dispatcher) {
        val quotes = createQuotes("1")
        val viewModel = DeletedQuoteViewModel(quotes)
        val gate = quotes.holdNext()
        viewModel.delete("1", 5.seconds)
        runCurrent()

        viewModel.confirmPending()
        gate.complete(Unit)
        runCurrent()

        assertNull(viewModel.notice.value)
        assertFalse(quotes.restoreQuote("1"))
    }

    @Test
    fun deletedAfterConfirmPending_canBeUndone() = runTest(dispatcher) {
        val quotes = createQuotes("1", "2")
        val viewModel = DeletedQuoteViewModel(quotes)
        val gate = quotes.holdNext()
        viewModel.delete("1", 5.seconds)
        runCurrent()
        viewModel.confirmPending()

        viewModel.delete("2", 5.seconds)
        gate.complete(Unit)
        runCurrent()

        assertEquals("2", viewModel.notice.value?.quoteId)
        assertFalse(quotes.restoreQuote("1"))
        assertTrue(quotes.restoreQuote("2"))
    }

    @Test
    fun secondDeleteWhileTheFirstRuns_startsAfterTheFirstIsConfirmed() = runTest(dispatcher) {
        val quotes = createQuotes("1", "2")
        val viewModel = DeletedQuoteViewModel(quotes)
        val gate = quotes.holdNext()

        viewModel.delete("1", 5.seconds)
        viewModel.delete("2", 5.seconds)
        runCurrent()
        assertEquals(listOf("delete 1"), quotes.calls)
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf("delete 1", "confirm 1", "delete 2"), quotes.calls)
        assertEquals("2", viewModel.notice.value?.quoteId)
        viewModel.undo(viewModel.notice.value!!.deletionId)
        runCurrent()
        assertTrue(quotes.isVisible("2"))
        assertFalse(quotes.restoreQuote("1"))
    }

    @Test
    fun sameQuotePressedAgainWhileDeleting_keepsTheFirstUndo() = runTest(dispatcher) {
        val quotes = createQuotes("1")
        val viewModel = DeletedQuoteViewModel(quotes)
        val gate = quotes.holdNext()
        viewModel.delete("1", 5.seconds)
        viewModel.delete("1", 5.seconds)
        runCurrent()

        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf("delete 1"), quotes.calls)
        viewModel.undo(viewModel.notice.value!!.deletionId)
        runCurrent()
        assertTrue(quotes.isVisible("1"))
    }

    @Test
    fun deletingTheSameQuoteRightAfterUndo_waitsForTheRestore() = runTest(dispatcher) {
        val quotes = createQuotes("1")
        val viewModel = DeletedQuoteViewModel(quotes)
        viewModel.delete("1", 5.seconds)
        runCurrent()
        val firstDeletionId = viewModel.notice.value!!.deletionId
        val gate = quotes.holdNext()

        viewModel.undo(firstDeletionId)
        viewModel.delete("1", 5.seconds)
        runCurrent()
        assertNull(viewModel.notice.value)
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf("delete 1", "restore 1", "delete 1"), quotes.calls)
        assertTrue(viewModel.notice.value!!.deletionId != firstDeletionId)
        assertTrue(quotes.restoreQuote("1"))
    }

    @Test
    fun clearedDuringADelete_finishesEveryWaitingDelete() = runTest(dispatcher) {
        val quotes = createQuotes("1", "2")
        val store = ViewModelStore()
        val viewModel = ViewModelProvider.create(
            store,
            viewModelFactory { initializer { DeletedQuoteViewModel(quotes) } },
        )[DeletedQuoteViewModel::class]
        val gate = quotes.holdNext()
        viewModel.delete("1", Duration.INFINITE)
        viewModel.delete("2", Duration.INFINITE)
        runCurrent()

        store.clear()
        gate.complete(Unit)
        runCurrent()

        assertNull(viewModel.notice.value)
        assertFalse(quotes.restoreQuote("1"))
        assertFalse(quotes.restoreQuote("2"))
        assertEquals(0, quotes.observeQuoteCount().first())
    }

    @Test
    fun undoWindow_startsWhenTheToastAppears() = runTest(dispatcher) {
        val quotes = createQuotes("1")
        val viewModel = DeletedQuoteViewModel(quotes)
        val gate = quotes.holdNext()
        viewModel.delete("1", 5.seconds)
        advanceTimeBy(4.seconds)
        gate.complete(Unit)
        runCurrent()

        advanceTimeBy(4.seconds)

        assertEquals("1", viewModel.notice.value?.quoteId)
    }

    private suspend fun TestScope.createQuotes(vararg quoteIds: String): HeldQuoteRepository {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("b"))
        fixture.quotes.addQuotes("b", quoteIds.map { sampleNewQuote(it) })
        return HeldQuoteRepository(fixture.quotes)
    }

    private suspend fun QuoteRepository.isVisible(quoteId: String): Boolean =
        observeQuote(quoteId).first() != null

    /** 다음 삭제나 되돌리기를 문이 열릴 때까지 멈춘다. */
    private class HeldQuoteRepository(
        private val memory: QuoteRepository,
    ) : QuoteRepository by memory {
        val calls = mutableListOf<String>()
        private var nextGate: CompletableDeferred<Unit>? = null

        fun holdNext(): CompletableDeferred<Unit> {
            return CompletableDeferred<Unit>().also { gate -> nextGate = gate }
        }

        override suspend fun deleteQuote(quoteId: String, undoWindow: Duration): DeleteQuoteResult {
            calls += "delete $quoteId"
            passGate()
            return memory.deleteQuote(quoteId, undoWindow)
        }

        override fun confirmDelete(quoteId: String, deletionId: Long) {
            calls += "confirm $quoteId"
            memory.confirmDelete(quoteId, deletionId)
        }

        override suspend fun restoreQuote(quoteId: String): Boolean {
            calls += "restore $quoteId"
            passGate()
            return memory.restoreQuote(quoteId)
        }

        private suspend fun passGate() {
            val gate = nextGate
            nextGate = null
            gate?.await()
        }
    }
}
