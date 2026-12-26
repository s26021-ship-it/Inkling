package com.project.inkling.ui.home

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.ReadingStatus
import java.time.LocalDate
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun uiState_beforeSubscription_isLoading() = runTest(dispatcher) {
        val home = Home(this)

        assertEquals(HomeUiState.Loading, home.viewModel.uiState.value)
    }

    @Test
    fun uiState_withoutQuotes_isEmpty() = runTest(dispatcher) {
        val home = Home(this)
        val subscription = home.subscribe()

        assertEquals(HomeUiState.Empty, home.viewModel.uiState.value)
        subscription.cancel()
    }

    @Test
    fun uiState_withQuotes_showsDailyQuoteCountsAndTwoRecentQuotes() = runTest(dispatcher) {
        val home = Home(this)
        home.addQuotes("first", "second", "third")
        val subscription = home.subscribe()

        val content = home.content()

        assertEquals("first", content.dailyQuote?.quote?.id)
        assertEquals(LocalDate.of(2026, 12, 23), content.dailyQuote?.date)
        assertEquals(3, content.quoteCount)
        assertEquals(2, content.recentQuotes.size)
        assertEquals(0, content.finishedBookCount)
        subscription.cancel()
    }

    @Test
    fun otherQuote_changesOnlyTheCard_andSurvivesRecreation() = runTest(dispatcher) {
        val home = Home(this)
        home.addQuotes("first", "second")
        val subscription = home.subscribe()

        home.viewModel.onOtherQuoteClick()

        assertEquals("second", home.content().dailyQuote?.quote?.id)
        subscription.cancel()

        val recreated = home.newViewModel()
        val recreatedSubscription = recreated.uiState.launchIn(this)
        val content = recreated.uiState.value as HomeUiState.Content
        assertEquals("second", content.dailyQuote?.quote?.id)
        recreatedSubscription.cancel()

        // 앱, 위젯, 알림이 함께 쓰는 오늘의 문장은 바뀌지 않는다.
        val freshViewModel = home.newViewModel(SavedStateHandle())
        val freshSubscription = freshViewModel.uiState.launchIn(this)
        val fresh = freshViewModel.uiState.value as HomeUiState.Content
        assertEquals("first", fresh.dailyQuote?.quote?.id)
        freshSubscription.cancel()
    }

    @Test
    fun otherQuote_withOneQuote_keepsIt() = runTest(dispatcher) {
        val home = Home(this)
        home.addQuotes("only")
        val subscription = home.subscribe()

        home.viewModel.onOtherQuoteClick()

        assertEquals("only", home.content().dailyQuote?.quote?.id)
        subscription.cancel()
    }

    @Test
    fun otherQuote_whenDeleted_returnsToDailyQuoteUntilRestored() = runTest(dispatcher) {
        val home = Home(this)
        home.addQuotes("first", "second")
        val subscription = home.subscribe()
        home.viewModel.onOtherQuoteClick()

        home.fixture.quotes.deleteQuote("second")
        assertEquals("first", home.content().dailyQuote?.quote?.id)

        home.fixture.quotes.restoreQuote("second")
        assertEquals("second", home.content().dailyQuote?.quote?.id)
        subscription.cancel()
    }

    @Test
    fun dailyQuotePendingDelete_showsTheNextQuoteUntilRestored() = runTest(dispatcher) {
        val home = Home(this)
        home.addQuotes("first", "second")
        val subscription = home.subscribe()

        home.fixture.quotes.deleteQuote("first")

        assertEquals("second", home.content().dailyQuote?.quote?.id)
        assertEquals(1, home.content().quoteCount)
        home.fixture.quotes.restoreQuote("first")
        assertEquals("first", home.content().dailyQuote?.quote?.id)
        subscription.cancel()
    }

    @Test
    fun otherQuote_staysWhenTheOriginalDailyQuoteIsDeleted() = runTest(dispatcher) {
        val home = Home(this)
        home.addQuotes("first", "second", "third")
        val subscription = home.subscribe()
        home.viewModel.onOtherQuoteClick()
        home.viewModel.onOtherQuoteClick()

        home.fixture.quotes.deleteQuote("first")

        assertEquals("third", home.content().dailyQuote?.quote?.id)
        subscription.cancel()
    }

    @Test
    fun resubscription_recalculatesYearAndDropsYesterdaysOtherQuote() = runTest(dispatcher) {
        val home = Home(this)
        home.addQuotes("first", "second", "third")
        home.fixture.books.saveReview(
            bookId = BOOK_ID,
            status = ReadingStatus.FINISHED,
            rating = null,
            startDate = null,
            endDate = LocalDate.of(2026, 12, 1),
            review = null,
        )
        val subscription = home.subscribe()
        assertEquals(1, home.content().finishedBookCount)
        home.viewModel.onOtherQuoteClick()
        home.viewModel.onOtherQuoteClick()
        assertEquals("third", home.content().dailyQuote?.quote?.id)
        subscription.cancel()
        advanceTimeBy(6_000)
        runCurrent()

        home.fixture.time.advanceBy(30.days)
        val nextSubscription = home.subscribe()
        runCurrent()

        assertEquals(0, home.content().finishedBookCount)
        assertEquals(LocalDate.of(2027, 1, 22), home.content().dailyQuote?.date)
        // 어제 고른 "third"가 아니라 아직 보여 준 적 없는 새 날의 문장이다.
        assertEquals("second", home.content().dailyQuote?.quote?.id)
        nextSubscription.cancel()
    }

    private class Home(private val scope: TestScope) {
        val fixture = RecordTestFixture(scope.backgroundScope)
        private val savedStateHandle = SavedStateHandle()
        val viewModel = newViewModel()

        fun newViewModel(handle: SavedStateHandle = savedStateHandle) = HomeViewModel(
            quoteRepository = fixture.quotes,
            bookRepository = fixture.books,
            currentTime = fixture.time,
            savedStateHandle = handle,
        )

        suspend fun addQuotes(vararg ids: String) {
            fixture.books.addBook(sampleNewBook(BOOK_ID))
            ids.forEach { id ->
                fixture.quotes.addQuotes(BOOK_ID, listOf(sampleNewQuote(id)))
                fixture.time.advanceBy(1.seconds)
            }
        }

        fun subscribe(): Job = viewModel.uiState.launchIn(scope)

        fun content() = viewModel.uiState.value as HomeUiState.Content
    }

    private companion object {
        const val BOOK_ID = "book"
    }
}
