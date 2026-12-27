package com.project.inkling.ui.quote.save

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.draft.memoryDraftStore
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuoteSaveViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private suspend fun TestScope.fixtureWithBooks(vararg ids: String): RecordTestFixture {
        val fixture = RecordTestFixture(backgroundScope)
        ids.forEach { id -> fixture.books.addBook(sampleNewBook(id)) }
        return fixture
    }

    private fun TestScope.viewModel(
        fixture: RecordTestFixture,
        quotes: List<String> = listOf("첫 문장"),
        initialBookId: String? = null,
        initialPage: Int? = null,
    ): QuoteSaveViewModel = QuoteSaveViewModel(
        args = QuoteSaveArgs(quotes, initialBookId, initialPage),
        bookRepository = fixture.books,
        quoteRepository = fixture.quotes,
        settingsRepository = fixture.settings,
        savedStateHandle = SavedStateHandle(),
        draftStore = memoryDraftStore(fixture.time),
    ).also { settle() }

    private val QuoteSaveViewModel.state: QuoteSaveUiState
        get() = uiState.value

    @Test
    fun save_isDisabledUntilBookIsChosen() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture)

        assertNull(viewModel.state.selectedBook)
        assertFalse(viewModel.state.isSaveEnabled)
        viewModel.save()
        settle()
        assertEquals(0, fixture.quotes.observeQuoteCount().first())

        viewModel.selectBook("a")
        settle()

        assertEquals("a", viewModel.state.selectedBook?.id)
        assertTrue(viewModel.state.isSaveEnabled)
        assertEquals("a", fixture.settings.observeSettings().first().lastSelectedBookId)
    }

    @Test
    fun save_isDisabledWhenAnyQuoteIsBlank() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, listOf("하나", "둘"), initialBookId = "a")

        viewModel.state.quotes[1].textState.setTextAndPlaceCursorAtEnd("   ")
        settle()

        assertFalse(viewModel.state.isSaveEnabled)
        viewModel.save()
        settle()
        assertEquals(0, fixture.quotes.observeQuoteCount().first())
    }

    @Test
    fun save_twiceInARow_savesOnce_withTrimmedTextPageAndThought() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, listOf(" 하나 ", "둘"), "a", initialPage = 92)
        viewModel.state.quotes[0].thoughtState.setTextAndPlaceCursorAtEnd("생각")
        settle()

        viewModel.save()
        viewModel.save()
        settle()

        val saved = fixture.quotes.observeBookQuotes("a").first().sortedBy { it.text }
        assertEquals(listOf("둘", "하나"), saved.map { it.text })
        assertEquals(listOf(92, 92), saved.map { it.page })
        assertEquals(listOf(null, "생각"), saved.map { it.thought })
        val result = viewModel.state.savedResult
        assertEquals("a", result?.bookId)
        assertEquals(2, result?.quoteIds?.size)
        assertFalse(viewModel.state.isSaveEnabled)

        viewModel.consumeSavedResult()
        viewModel.save()
        settle()
        assertNull(viewModel.state.savedResult)
        assertEquals(2, fixture.quotes.observeQuoteCount().first())
    }

    @Test
    fun save_zeroOrEmptyPage_isStoredAsNull() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, initialBookId = "a")
        viewModel.state.pageState.setTextAndPlaceCursorAtEnd("0")
        settle()

        viewModel.save()
        settle()

        assertNull(fixture.quotes.observeBookQuotes("a").first().single().page)
    }

    @Test
    fun save_whenBookIsGone_clearsSelectionAndKeepsInput() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, initialBookId = "a")

        fixture.books.deleteBook("a")
        viewModel.save()
        settle()

        assertNull(viewModel.state.selectedBook)
        assertNull(viewModel.state.savedResult)
        assertFalse(viewModel.state.isSaving)
        assertEquals("첫 문장", viewModel.state.quotes.single().textState.text.toString())
    }

    @Test
    fun bookNotFoundFromRepository_showsGuideToast() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, initialBookId = "a")
        val saveDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(saveDispatcher)

        viewModel.save()
        fixture.books.deleteBook("a")
        settle()

        assertEquals(QuoteSaveToastType.BOOK_MISSING, viewModel.state.toast?.type)
        assertNull(viewModel.state.selectedBook)
        assertFalse(viewModel.state.isSaving)
    }

    @Test
    fun initialBook_winsOverLastSelectedBook() = runTest {
        val fixture = fixtureWithBooks("a", "b")
        fixture.settings.setLastSelectedBook("a")

        assertEquals("b", viewModel(fixture, initialBookId = "b").state.selectedBook?.id)
        assertEquals("a", viewModel(fixture).state.selectedBook?.id)
        assertEquals("a", viewModel(fixture, initialBookId = "gone").state.selectedBook?.id)
    }

    @Test
    fun deletedSelectedBook_isDeselected() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, initialBookId = "a")

        fixture.books.deleteBook("a")
        settle()

        assertNull(viewModel.state.selectedBook)
        assertNull(viewModel.state.selectedBookId)
    }

    @Test
    fun addedBook_isSelectedAndInputIsKept() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, initialBookId = "a")
        viewModel.state.quotes.single().textState.setTextAndPlaceCursorAtEnd("고친 문장")
        viewModel.state.quotes.single().thoughtState.setTextAndPlaceCursorAtEnd("생각")

        fixture.books.addBook(sampleNewBook("new"))
        viewModel.selectBook("new")
        settle()

        assertEquals("new", viewModel.state.selectedBook?.id)
        assertEquals("고친 문장", viewModel.state.quotes.single().textState.text.toString())
        assertEquals("생각", viewModel.state.quotes.single().thoughtState.text.toString())
    }

    @Test
    fun removeQuote_toOne_thenUndo_restoresPosition() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, listOf("하나", "둘"), "a", initialPage = 7)
        val (first, second) = viewModel.state.quotes
        second.thoughtState.setTextAndPlaceCursorAtEnd("남는 생각")

        viewModel.removeQuote(first.id)
        settle()

        assertEquals(listOf(second.id), viewModel.state.quotes.map { it.id })
        assertEquals("남는 생각", viewModel.state.quotes.single().thoughtState.text.toString())
        assertEquals("7", viewModel.state.pageState.text.toString())
        assertEquals(QuoteSaveToastType.QUOTE_REMOVED, viewModel.state.toast?.type)

        viewModel.removeQuote(second.id)
        settle()
        assertEquals(1, viewModel.state.quotes.size)

        viewModel.undoRemove()
        settle()

        assertEquals(listOf(first.id, second.id), viewModel.state.quotes.map { it.id })
        assertNull(viewModel.state.toast)
    }

    @Test
    fun removeTwice_undoRestoresOnlyLast_withNewToastId() = runTest {
        val fixture = fixtureWithBooks()
        val viewModel = viewModel(fixture, listOf("하나", "둘", "셋"))
        val ids = viewModel.state.quotes.map { it.id }

        viewModel.removeQuote(ids[0])
        settle()
        val firstToastId = viewModel.state.toast?.id
        viewModel.removeQuote(ids[1])
        settle()
        assertTrue(viewModel.state.toast!!.id != firstToastId)

        viewModel.undoRemove()
        settle()

        assertEquals(listOf(ids[1], ids[2]), viewModel.state.quotes.map { it.id })
    }

    @Test
    fun recognizedQuotes_areAlwaysUnsaved() = runTest {
        val viewModel = viewModel(fixtureWithBooks())

        assertTrue(viewModel.state.hasUnsavedInput)
        assertFalse(viewModel.requestClose())
        settle()
        assertEquals(LeaveTarget.CLOSE, viewModel.state.leaveTarget)

        viewModel.dismissLeaveDialog()
        settle()
        assertNull(viewModel.state.leaveTarget)
    }

    @Test
    fun directInput_isUnsavedOnlyWithInput() = runTest {
        val fixture = fixtureWithBooks("a")
        val viewModel = viewModel(fixture, quotes = emptyList(), initialBookId = "a")

        assertFalse(viewModel.state.hasUnsavedInput)
        assertTrue(viewModel.requestClose())
        assertFalse(viewModel.state.isSaveEnabled)

        val draft = viewModel.state.quotes.single()
        val inputs = listOf(draft.textState, draft.thoughtState, viewModel.state.pageState)
        inputs.forEach { input ->
            input.setTextAndPlaceCursorAtEnd("1")
            settle()
            assertTrue(viewModel.state.hasUnsavedInput)
            input.clearText()
            settle()
            assertFalse(viewModel.state.hasUnsavedInput)
        }
    }

    @Test
    fun requestClose_afterSave_showsNoDialog() = runTest {
        val viewModel = viewModel(fixtureWithBooks("a"), initialBookId = "a")

        viewModel.save()
        settle()

        assertNotNull(viewModel.state.savedResult)
        assertFalse(viewModel.requestClose())
        settle()
        assertNull(viewModel.state.leaveTarget)
    }

    @Test
    fun camera_withoutInput_opensImmediately() = runTest {
        val viewModel = viewModel(fixtureWithBooks("a"), quotes = emptyList(), initialBookId = "a")

        assertTrue(viewModel.requestCamera())
        settle()

        assertNull(viewModel.state.leaveTarget)
    }

    @Test
    fun camera_withInput_asksFirst() = runTest {
        val viewModel = viewModel(fixtureWithBooks("a"), quotes = emptyList(), initialBookId = "a")
        viewModel.state.quotes.single().textState.setTextAndPlaceCursorAtEnd("쓰던 문장")
        settle()

        assertFalse(viewModel.requestCamera())
        settle()
        assertEquals(LeaveTarget.CAMERA, viewModel.state.leaveTarget)

        viewModel.dismissLeaveDialog()
        settle()
        assertNull(viewModel.state.leaveTarget)

        viewModel.requestCamera()
        assertEquals(LeaveTarget.CAMERA, viewModel.confirmLeave())
        settle()
        assertNull(viewModel.state.leaveTarget)

        viewModel.requestClose()
        assertEquals(LeaveTarget.CLOSE, viewModel.confirmLeave())
    }

    @Test
    fun undoRemove_keepsThoughtFieldsOpenForWrittenThoughts() = runTest {
        val viewModel = viewModel(fixtureWithBooks(), listOf("하나", "둘"))
        val (first, second) = viewModel.state.quotes
        viewModel.removeQuote(second.id)
        settle()
        first.thoughtState.setTextAndPlaceCursorAtEnd("생각")
        settle()

        viewModel.undoRemove()
        settle()
        first.thoughtState.clearText()
        settle()

        assertTrue(viewModel.state.quotes.first().showsThought)
        assertFalse(viewModel.state.quotes.last().showsThought)
    }

    @Test
    fun dismissToast_withStaleId_keepsCurrentToast() = runTest {
        val viewModel = viewModel(fixtureWithBooks(), listOf("하나", "둘", "셋"))
        val ids = viewModel.state.quotes.map { it.id }
        viewModel.removeQuote(ids[0])
        settle()
        val staleToastId = viewModel.state.toast!!.id
        viewModel.removeQuote(ids[1])
        settle()

        viewModel.dismissToast(staleToastId)
        settle()

        assertNotNull(viewModel.state.toast)
        viewModel.undoRemove()
        settle()
        assertEquals(2, viewModel.state.quotes.size)
    }
}
