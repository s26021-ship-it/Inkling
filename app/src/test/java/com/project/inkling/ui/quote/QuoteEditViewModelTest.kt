package com.project.inkling.ui.quote

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.ui.quote.edit.QuoteEditContent
import com.project.inkling.ui.quote.edit.QuoteEditExit
import com.project.inkling.ui.quote.edit.QuoteEditViewModel
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuoteEditViewModelTest {
    @Test
    fun unchangedInput_leavesWithoutAsking() = runViewModelTest {
        val viewModel = viewModel(fixtureOf(testQuote("1", page = 98, thought = "생각")))
        settle()

        viewModel.requestBack()

        assertEquals(QuoteEditExit.BACK, viewModel.uiState.value.exit)
    }

    @Test
    fun changedInput_asksBeforeLeaving() = runViewModelTest {
        val viewModel = viewModel(fixtureOf(testQuote("1")))
        settle()
        viewModel.content().thoughtState.setTextAndPlaceCursorAtEnd("새 생각")
        settle()

        viewModel.requestBack()
        assertTrue(viewModel.uiState.value.isLeaveDialogShown)
        assertNull(viewModel.uiState.value.exit)

        viewModel.keepEditing()
        assertFalse(viewModel.uiState.value.isLeaveDialogShown)
    }

    @Test
    fun save_updatesTheQuoteWithoutTrimmingAndTreatsZeroPageAsNone() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1", page = 98))
        val viewModel = viewModel(fixture)
        settle()
        viewModel.content().textState.setTextAndPlaceCursorAtEnd("고친 문장")
        viewModel.content().pageState.setTextAndPlaceCursorAtEnd("0")
        viewModel.content().thoughtState.setTextAndPlaceCursorAtEnd(" 생각 ")
        viewModel.selectBook("other") {}
        settle()

        viewModel.save()
        viewModel.save()
        settle()

        val saved = fixture.quotes.observeQuote("1").first()!!.quote
        assertEquals("고친 문장", saved.text)
        assertEquals("other", saved.bookId)
        assertNull(saved.page)
        assertEquals(" 생각 ", saved.thought)
        assertEquals(QuoteEditExit.SAVED, viewModel.uiState.value.exit)
        assertFalse(viewModel.content().canSave)
    }

    @Test
    fun blankText_cannotBeSaved() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val viewModel = viewModel(fixture)
        settle()
        viewModel.content().textState.setTextAndPlaceCursorAtEnd("  ")
        settle()

        viewModel.save()

        assertFalse(viewModel.content().canSave)
        assertNull(viewModel.uiState.value.exit)
        assertEquals("문장 1", fixture.quotes.observeQuote("1").first()!!.quote.text)
    }

    @Test
    fun restoredInput_isNotOverwrittenByTheStoredQuote() = runViewModelTest {
        val fixture = fixtureOf(testQuote("1"))
        val handle = SavedStateHandle()
        val first = viewModel(fixture, handle)
        settle()
        first.startEditingQuote()
        first.content().textState.setTextAndPlaceCursorAtEnd("쓰던 문장")
        first.selectBook("other") {}
        settle()

        val restored = viewModel(fixture, handle)
        settle()

        assertEquals("쓰던 문장", restored.content().textState.text.toString())
        assertEquals("other", restored.content().bookId)
        assertTrue(restored.content().isEditingQuote)
        restored.requestBack()
        assertTrue(restored.uiState.value.isLeaveDialogShown)
    }

    @Test
    fun unknownBook_isNotAppliedOrConsumed() = runViewModelTest {
        val viewModel = viewModel(fixtureOf(testQuote("1")))
        var isConsumed = false

        viewModel.selectBook("missing") { isConsumed = true }
        settle()

        assertFalse(isConsumed)
        assertEquals("book", viewModel.content().bookId)
    }

    @Test
    fun leaving_removesTheKeptInput() = runViewModelTest {
        val leaves = listOf<QuoteEditViewModel.() -> Unit>({ discardAndLeave() }, { save() })
        leaves.forEach { leave ->
            val handle = SavedStateHandle()
            val viewModel = viewModel(fixtureOf(testQuote("1")), handle)
            settle()
            viewModel.startEditingQuote()
            viewModel.content().textState.setTextAndPlaceCursorAtEnd("쓰던 문장")
            viewModel.selectBook("other") {}
            settle()
            assertFalse(handle.keys().isEmpty())

            viewModel.content().textState.setTextAndPlaceCursorAtEnd("나가기 직전")
            viewModel.leave()
            settle()

            assertEquals(emptySet<String>(), handle.keys())
        }
    }

    private fun viewModel(
        fixture: RecordTestFixture,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = QuoteEditViewModel("1", handle, fixture.quotes, fixture.books)

    private fun QuoteEditViewModel.content() = uiState.value.content as QuoteEditContent.Content
}
