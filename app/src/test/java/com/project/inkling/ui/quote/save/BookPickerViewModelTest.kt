package com.project.inkling.ui.quote.save

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BookPickerViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun noBooks_isDistinctFromNoSearchResult() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = BookPickerViewModel(fixture.books)
        settle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.hasNoBooks)

        fixture.books.addBook(sampleNewBook("a", title = "데미안"))
        viewModel.uiState.value.queryState.setTextAndPlaceCursorAtEnd("없는 책")
        settle()

        assertFalse(viewModel.uiState.value.hasNoBooks)
        assertTrue(viewModel.uiState.value.books.isEmpty())

        viewModel.uiState.value.queryState.setTextAndPlaceCursorAtEnd("데미")
        settle()
        assertEquals(listOf("a"), viewModel.uiState.value.books.map { it.id })

        viewModel.clearQuery()
        settle()
        assertEquals("", viewModel.uiState.value.queryState.text.toString())
    }
}
