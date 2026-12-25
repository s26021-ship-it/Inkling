package com.project.inkling.ui.navigation

import com.project.inkling.data.repository.DeleteQuoteResult
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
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
        val fixture = createFixture()
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        val deleted = fixture.quotes.deleteQuote("1", 5.seconds) as DeleteQuoteResult.Deleted
        viewModel.onQuoteDeleted("1", deleted.deletionId, 5.seconds)

        advanceTimeBy(5.seconds - 1.milliseconds)
        runCurrent()
        assertNotNull(viewModel.notice.value)

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertNull(viewModel.notice.value)
        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun undo_beforeExpiry_restoresAndStopsTheTimer() = runTest(dispatcher) {
        val fixture = createFixture()
        val viewModel = DeletedQuoteViewModel(fixture.quotes)
        val deleted = fixture.quotes.deleteQuote("1", 5.seconds) as DeleteQuoteResult.Deleted
        viewModel.onQuoteDeleted("1", deleted.deletionId, 5.seconds)

        viewModel.undo(deleted.deletionId)
        advanceTimeBy(10.seconds)
        runCurrent()

        assertNull(viewModel.notice.value)
        // 되살린 문장이 남아 있어 다시 지울 수 있다.
        assertTrue(fixture.quotes.deleteQuote("1") is DeleteQuoteResult.Deleted)
    }

    private suspend fun TestScope.createFixture(): RecordTestFixture {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("b"))
        fixture.quotes.addQuotes("b", listOf(sampleNewQuote("1")))
        return fixture
    }
}
