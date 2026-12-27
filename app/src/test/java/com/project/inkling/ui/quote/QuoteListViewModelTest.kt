package com.project.inkling.ui.quote

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.QuoteGroupRequest
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.domain.QuoteSort
import com.project.inkling.ui.quote.list.QuoteListContent
import com.project.inkling.ui.quote.list.QuoteListViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuoteListViewModelTest {
    @Test
    fun editedToast_isShownUntilItIsDismissed() = runViewModelTest {
        val viewModel = viewModel(fixtureOf(testQuote("1")))

        viewModel.onQuoteEdited()
        settle()
        val firstId = viewModel.uiState.value.editedToastId!!
        viewModel.onQuoteEdited()
        // 이미 바뀐 앞 토스트의 닫기는 새 토스트를 닫지 않는다.
        viewModel.dismissToast(firstId)
        settle()
        val secondId = viewModel.uiState.value.editedToastId!!
        assertTrue(secondId != firstId)

        viewModel.dismissToast(secondId)
        settle()
        assertNull(viewModel.uiState.value.editedToastId)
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

        fixture.quotes.deleteQuote("1")
        settle()
        assertEquals(QuoteListContent.Empty, viewModel.uiState.value.content)
    }

    @Test
    fun loadMore_addsSixtyWithoutGoingBackToLoading() = runViewModelTest {
        val quotes = HeldGroupsRepository(fixtureOf(*testQuotes(130)).quotes)
        val viewModel = QuoteListViewModel(SavedStateHandle(), quotes)
        viewModel.expandGroup("month-2026-12")
        settle()
        assertEquals(60, viewModel.shownCount())
        assertEquals(0, viewModel.content().groups.single().hiddenCount)
        assertTrue(viewModel.content().groups.single().hasMore)

        quotes.gate = CompletableDeferred()
        viewModel.loadMore()
        // 읽는 동안 또 불러도 한 번만 늘린다.
        viewModel.loadMore()
        settle()
        assertEquals(60, viewModel.shownCount())
        quotes.gate!!.complete(Unit)
        settle()
        assertEquals(120, viewModel.shownCount())

        viewModel.loadMore()
        settle()
        assertEquals(130, viewModel.shownCount())
        assertFalse(viewModel.content().hasMore)
    }

    @Test
    fun expandedGroupAndLoadedRows_areRestored() = runViewModelTest {
        val fixture = fixtureOf(*testQuotes(130))
        val savedStateHandle = SavedStateHandle()
        val viewModel = QuoteListViewModel(savedStateHandle, fixture.quotes)
        settle()
        assertEquals(3, viewModel.shownCount())
        viewModel.expandGroup("month-2026-12")
        settle()
        viewModel.loadMore()
        settle()

        val restored = QuoteListViewModel(savedStateHandle, fixture.quotes)
        settle()

        assertEquals(120, restored.shownCount())
    }

    @Test
    fun newQueryOrSort_startsFromTheFirstSixty() = runViewModelTest {
        val viewModel = viewModel(fixtureOf(*testQuotes(130)))
        viewModel.expandGroup("month-2026-12")
        viewModel.expandGroup("book-book")
        settle()
        viewModel.loadMore()
        settle()

        viewModel.selectSort(QuoteSort.BOOK)
        settle()
        assertEquals(60, viewModel.shownCount())
        viewModel.loadMore()
        settle()
        viewModel.content().queryState.setTextAndPlaceCursorAtEnd("문장")
        settle()
        assertEquals(60, viewModel.shownCount())
    }

    @Test
    fun groupNotReadYet_hasNoHeader() = runViewModelTest {
        val november = testQuote("old", createdAt = "2026-11-02T00:00:00Z")
        val viewModel = viewModel(fixtureOf(*testQuotes(60), november))
        viewModel.expandGroup("month-2026-12")
        settle()
        assertEquals(listOf("month-2026-12"), viewModel.content().groups.map { it.key })
        assertTrue(viewModel.content().hasMore)

        viewModel.loadMore()
        settle()

        assertEquals(
            listOf("month-2026-12", "month-2026-11"),
            viewModel.content().groups.map { it.key },
        )
    }

    private class HeldGroupsRepository(
        private val memory: QuoteRepository,
    ) : QuoteRepository by memory {
        var gate: CompletableDeferred<Unit>? = null

        override fun observeQuoteGroups(request: QuoteGroupRequest) =
            memory.observeQuoteGroups(request).onStart { gate?.await() }
    }

    private fun testQuotes(count: Int) = Array(count) { index -> testQuote("q$index") }

    private fun viewModel(fixture: RecordTestFixture) =
        QuoteListViewModel(SavedStateHandle(), fixture.quotes)

    private fun QuoteListViewModel.shownCount() = content().groups.sumOf { it.quotes.size }

    private fun QuoteListViewModel.content() = uiState.value.content as QuoteListContent.Content
}
