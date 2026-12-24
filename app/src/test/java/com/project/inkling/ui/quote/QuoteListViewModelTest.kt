package com.project.inkling.ui.quote

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.project.inkling.data.repository.DeleteQuoteResult
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.domain.QuoteSort
import com.project.inkling.ui.quote.list.PendingQuoteDeletion
import com.project.inkling.ui.quote.list.QuoteListContent
import com.project.inkling.ui.quote.list.QuoteListToast
import com.project.inkling.ui.quote.list.QuoteListViewModel
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuoteListViewModelTest {
    @Test
    fun undoAfterTwoDeletions_restoresTheLastAndPurgesTheFirst() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"), testQuote("2"))
        val viewModel = viewModel(fixture)

        val first = fixture.delete("1")
        viewModel.onQuoteDeleted(first)
        val second = fixture.delete("2")
        viewModel.onQuoteDeleted(second)
        viewModel.undoDeletion(second.deletionId)
        settle()

        assertEquals(1, fixture.quotes.observeQuoteCount().first())
        assertFalse(fixture.quotes.restoreQuote("1"))
        assertNull(viewModel.uiState.value.toast)
    }

    @Test
    fun undoWithPastToastId_restoresNothing() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"), testQuote("2"))
        val viewModel = viewModel(fixture)
        val first = fixture.delete("1")
        viewModel.onQuoteDeleted(first)
        val second = fixture.delete("2")
        viewModel.onQuoteDeleted(second)

        viewModel.undoDeletion(first.deletionId)
        viewModel.dismissToast(first.deletionId)
        settle()

        assertEquals(0, fixture.quotes.observeQuoteCount().first())
        assertEquals(second.deletionId, viewModel.uiState.value.toast?.id)
        assertTrue(fixture.quotes.restoreQuote("2"))
    }

    @Test
    fun sameDeletionDeliveredAgain_doesNotShowTheToastAgain() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        val deletion = fixture.delete("1")
        viewModel.onQuoteDeleted(deletion)
        viewModel.undoDeletion(deletion.deletionId)

        viewModel.onQuoteDeleted(deletion)
        settle()

        assertNull(viewModel.uiState.value.toast)
        assertEquals(1, fixture.quotes.observeQuoteCount().first())
    }

    @Test
    fun dismissedToast_purgesTheQuote() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        val deletion = fixture.delete("1", Duration.INFINITE)
        viewModel.onQuoteDeleted(deletion)

        viewModel.dismissToast(deletion.deletionId)

        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun clearedViewModel_purgesThePendingQuote() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val store = ViewModelStore()
        val viewModel = ViewModelProvider.create(
            store,
            viewModelFactory { initializer { viewModel(fixture) } },
        )[QuoteListViewModel::class]
        viewModel.onQuoteDeleted(fixture.delete("1", Duration.INFINITE))

        store.clear()

        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun longerUndoWindow_delaysThePurgeByTheSameAmount() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        viewModel.onQuoteDeleted(fixture.delete("1", 30.seconds))

        pass(32.seconds - 1.milliseconds)
        assertTrue(fixture.quotes.restoreQuote("1"))

        fixture.delete("1", 30.seconds)
        pass(32.seconds)
        assertFalse(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun editedToast_usesItsOwnIdAndDoesNotCoverUndo() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)

        viewModel.onQuoteEdited()
        settle()
        val editedToast = viewModel.uiState.value.toast
        assertEquals(QuoteListToast.Kind.EDITED, editedToast?.kind)
        assertTrue(editedToast!!.id < 0)

        val deletion = fixture.delete("1")
        viewModel.onQuoteDeleted(deletion)
        viewModel.onQuoteEdited()
        settle()

        assertEquals(deletion.deletionId, viewModel.uiState.value.toast?.id)
        assertTrue(fixture.quotes.restoreQuote("1"))
    }

    @Test
    fun groups_showThreeUntilExpandedAndAllWhileSearching() = runViewModelTest {
        val december = (1..5).map { testQuote("d$it", createdAt = "2026-12-0${it}T00:00:00Z") }
        // 서울에서는 12월 1일이라 12월 묶음에 들어간다.
        val boundary = testQuote("edge", createdAt = "2026-11-30T16:00:00Z")
        val november = testQuote("n", createdAt = "2026-11-02T00:00:00Z")
        val fixture = fixtureOf(*(december + boundary + november).toTypedArray())
        val viewModel = viewModel(fixture)
        settle()

        var groups = viewModel.content().groups
        assertEquals(listOf("month-2026-12", "month-2026-11"), groups.map { it.key })
        assertEquals(6, groups.first().totalCount)
        assertEquals(3, groups.first().quotes.size)
        assertEquals(3, groups.first().hiddenCount)

        viewModel.expandGroup("month-2026-12")
        settle()
        assertEquals(0, viewModel.content().groups.first().hiddenCount)

        viewModel.selectSort(QuoteSort.BOOK)
        settle()
        groups = viewModel.content().groups
        assertEquals(listOf("book-book"), groups.map { it.key })
        assertEquals(3, groups.single().quotes.size)

        viewModel.content().queryState.setTextAndPlaceCursorAtEnd("문장 d")
        settle()
        assertEquals(5, viewModel.content().groups.single().quotes.size)
    }

    @Test
    fun noResultAndNoQuotes_areDifferentStates() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        settle()
        val queryState = viewModel.content().queryState

        queryState.setTextAndPlaceCursorAtEnd("없는 말")
        settle()
        assertTrue(viewModel.content().groups.isEmpty())
        assertEquals(1, viewModel.content().totalCount)

        viewModel.onQuoteDeleted(fixture.delete("1"))
        settle()
        assertEquals(QuoteListContent.Empty, viewModel.uiState.value.content)
        assertEquals(QuoteListToast.Kind.DELETED, viewModel.uiState.value.toast?.kind)
    }

    private fun viewModel(fixture: RecordTestFixture) =
        QuoteListViewModel(SavedStateHandle(), fixture.quotes, fixture.time)

    private fun QuoteListViewModel.content() = uiState.value.content as QuoteListContent.Content

    private suspend fun RecordTestFixture.delete(
        quoteId: String,
        undoWindow: Duration = 5.seconds,
    ): PendingQuoteDeletion {
        val result = quotes.deleteQuote(quoteId, undoWindow) as DeleteQuoteResult.Deleted
        return PendingQuoteDeletion(quoteId, result.deletionId)
    }
}
