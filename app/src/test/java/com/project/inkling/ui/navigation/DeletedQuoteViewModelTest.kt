package com.project.inkling.ui.navigation

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.DailyQuoteState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeletedQuoteViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun notice_expiresOnItsOwnAndCannotBeUndone() = runTest(dispatcher) {
        val fixture = createFixture("1")
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        viewModel.delete("1", 5.seconds)

        advanceTimeBy(5.seconds - 1.milliseconds)
        runCurrent()
        assertNotNull(viewModel.notice.value)

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertNull(viewModel.notice.value)
        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun longerUndoWindow_keepsTheNoticeThatMuchLonger() = runTest(dispatcher) {
        val fixture = createFixture("1")
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        viewModel.delete("1", 30.seconds)

        advanceTimeBy(30.seconds - 1.milliseconds)
        runCurrent()

        viewModel.undo(viewModel.notice.value!!.deletionId)
        runCurrent()
        assertTrue(fixture.isVisible("1"))
    }

    @Test
    fun undo_beforeExpiry_restoresAndStopsTheTimer() = runTest(dispatcher) {
        val fixture = createFixture("1")
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        viewModel.delete("1", 5.seconds)
        runCurrent()

        viewModel.undo(viewModel.notice.value!!.deletionId)
        advanceTimeBy(10.seconds)
        runCurrent()

        assertNull(viewModel.notice.value)
        assertTrue(fixture.isVisible("1"))
    }

    @Test
    fun consecutiveDeletes_confirmOnlyThePreviousOne() = runTest(dispatcher) {
        val fixture = createFixture("1", "2")
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        viewModel.delete("1", 5.seconds)
        runCurrent()
        val firstDeletionId = viewModel.notice.value!!.deletionId

        viewModel.delete("2", 5.seconds)
        runCurrent()

        assertFalse(fixture.quotes.restoreQuote("1"))
        // 앞 토스트에서 늦게 온 동작은 새 삭제에 닿지 않는다.
        viewModel.undo(firstDeletionId)
        viewModel.dismiss(firstDeletionId)
        assertEquals("2", viewModel.notice.value?.quoteId)
        viewModel.undo(viewModel.notice.value!!.deletionId)
        runCurrent()
        assertTrue(fixture.isVisible("2"))
    }

    @Test
    fun deletingTheSameQuoteTwice_canStillBeUndone() = runTest(dispatcher) {
        val fixture = createFixture("1")
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        viewModel.delete("1", 5.seconds)
        runCurrent()

        viewModel.delete("1", 5.seconds)
        runCurrent()

        val notice = viewModel.notice.value
        assertEquals("1", notice?.quoteId)
        viewModel.undo(notice!!.deletionId)
        runCurrent()
        assertTrue(fixture.isVisible("1"))
    }

    @Test
    fun deletingAMissingQuote_showsNothing() = runTest(dispatcher) {
        val viewModel = DeletedQuoteViewModel(createFixture("1").quotes)

        viewModel.delete("missing", 5.seconds)
        runCurrent()

        assertNull(viewModel.notice.value)
    }

    @Test
    fun unlimitedUndoWindow_isConfirmedWhenDismissed() = runTest(dispatcher) {
        val fixture = createFixture("1")
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        viewModel.delete("1", Duration.INFINITE)
        advanceTimeBy(1.days)
        runCurrent()

        viewModel.dismiss(viewModel.notice.value!!.deletionId)

        assertNull(viewModel.notice.value)
        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun unlimitedUndoWindow_isConfirmedWhenCleared() = runTest(dispatcher) {
        val fixture = createFixture("1")
        val store = ViewModelStore()
        val viewModel = ViewModelProvider.create(
            store,
            viewModelFactory { initializer { DeletedQuoteViewModel(fixture.quotes) } },
        )[DeletedQuoteViewModel::class]
        viewModel.delete("1", Duration.INFINITE)
        runCurrent()

        store.clear()

        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun confirmPending_skipsTheToastExitUntilTheNextDelete() = runTest(dispatcher) {
        val viewModel = DeletedQuoteViewModel(createFixture("1", "2").quotes)
        viewModel.delete("1", 5.seconds)
        runCurrent()
        assertFalse(viewModel.skipsToastExit.value)

        viewModel.confirmPending()
        assertNull(viewModel.notice.value)
        assertTrue(viewModel.skipsToastExit.value)

        viewModel.delete("2", 5.seconds)
        runCurrent()
        assertFalse(viewModel.skipsToastExit.value)
    }

    @Test
    fun toastEndingOnItsOwn_keepsTheToastExit() = runTest(dispatcher) {
        val viewModel = DeletedQuoteViewModel(createFixture("1", "2", "3").quotes)
        viewModel.delete("1", 5.seconds)
        advanceTimeBy(6.seconds)
        assertNull(viewModel.notice.value)
        assertFalse(viewModel.skipsToastExit.value)

        viewModel.delete("2", 5.seconds)
        runCurrent()
        viewModel.dismiss(viewModel.notice.value!!.deletionId)
        assertFalse(viewModel.skipsToastExit.value)

        viewModel.delete("3", 5.seconds)
        runCurrent()
        viewModel.undo(viewModel.notice.value!!.deletionId)
        assertFalse(viewModel.skipsToastExit.value)
    }

    @Test
    fun undoAfterDeletingTwoDailyQuotes_bringsBackTheSecond() = runTest(dispatcher) {
        val fixture = createFixture("1", "2", "3")
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        assertEquals("1", fixture.dailyQuoteId())
        viewModel.delete("1", 5.seconds)
        runCurrent()
        viewModel.delete("2", 5.seconds)
        runCurrent()
        assertEquals("3", fixture.dailyQuoteId())

        viewModel.undo(viewModel.notice.value!!.deletionId)
        runCurrent()

        assertEquals("2", fixture.dailyQuoteId())
    }

    @Test
    fun undoAfterDeletingTwoDailyQuotes_bringsBackTheSecondWhileObserved() = runTest(dispatcher) {
        // 앱처럼 삭제가 바로 실행돼, 구독자는 확정과 다음 삭제가 모두 끝난 상태만 본다.
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val fixture = createFixture("1", "2", "3")
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        val states = mutableListOf<DailyQuoteState>()
        backgroundScope.launch { fixture.quotes.observeDailyQuote().toList(states) }
        runCurrent()
        viewModel.delete("1", 5.seconds)
        runCurrent()
        viewModel.delete("2", 5.seconds)
        runCurrent()

        viewModel.undo(viewModel.notice.value!!.deletionId)
        runCurrent()

        assertEquals(
            listOf("1", "2", "3", "2"),
            states.map { (it as? DailyQuoteState.Shown)?.quote?.quote?.id },
        )
    }

    private suspend fun TestScope.createFixture(vararg quoteIds: String): RecordTestFixture {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("b"))
        fixture.quotes.addQuotes("b", quoteIds.map { sampleNewQuote(it) })
        return fixture
    }

    private suspend fun RecordTestFixture.isVisible(quoteId: String): Boolean =
        quotes.observeQuote(quoteId).first() != null

    private suspend fun RecordTestFixture.dailyQuoteId(): String? =
        (quotes.observeDailyQuote().first() as? DailyQuoteState.Shown)?.quote?.quote?.id
}
