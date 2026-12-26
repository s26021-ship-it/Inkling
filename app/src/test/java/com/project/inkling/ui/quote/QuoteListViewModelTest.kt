package com.project.inkling.ui.quote

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.domain.QuoteSort
import com.project.inkling.ui.quote.list.QuoteListContent
import com.project.inkling.ui.quote.list.QuoteListViewModel
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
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

    private fun viewModel(fixture: RecordTestFixture) =
        QuoteListViewModel(SavedStateHandle(), fixture.quotes, fixture.time)

    private fun QuoteListViewModel.content() = uiState.value.content as QuoteListContent.Content
}
