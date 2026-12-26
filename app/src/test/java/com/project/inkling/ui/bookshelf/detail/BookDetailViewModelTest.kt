package com.project.inkling.ui.bookshelf.detail

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.bookshelf.collect
import com.project.inkling.ui.bookshelf.viewModelTest
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookDetailViewModelTest {
    private val handle = SavedStateHandle()

    private suspend fun TestScope.fixture(vararg quoteIds: String): RecordTestFixture {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook(BOOK))
        fixture.quotes.addQuotes(BOOK, quoteIds.map { sampleNewQuote(it) })
        return fixture
    }

    private fun TestScope.viewModel(
        fixture: RecordTestFixture,
        savedIds: List<String> = emptyList(),
    ): BookDetailViewModel {
        val viewModel = BookDetailViewModel(
            bookId = BOOK,
            savedQuoteIds = SavedQuoteIds(savedIds),
            savedStateHandle = handle,
            bookRepository = fixture.books,
            quoteRepository = fixture.quotes,
            currentTime = fixture.time,
        )
        collect(viewModel.uiState)
        return viewModel
    }

    private fun BookDetailViewModel.content() = uiState.value as BookDetailUiState.Content

    @Test
    fun sameStatus_isIgnored() = viewModelTest {
        val viewModel = viewModel(fixture())

        viewModel.onStatusSelected(ReadingStatus.WANT)

        assertNull(viewModel.content().toast)
    }

    @Test
    fun finished_fillsEndDateAndUndoRestoresOnce() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)

        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        assertEquals(fixture.time.today(), viewModel.content().book.endDate)
        val toast = viewModel.content().toast as BookDetailToast.StatusChanged
        viewModel.onToastAction(toast.id)

        assertEquals(ReadingStatus.WANT, viewModel.content().book.status)
        assertNull(viewModel.content().book.endDate)
        viewModel.onStatusSelected(ReadingStatus.READING)
        viewModel.onToastAction(toast.id)
        assertEquals(ReadingStatus.READING, viewModel.content().book.status)
    }

    @Test
    fun leavingToEdit_dropsStatusUndo() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)
        viewModel.onStatusSelected(ReadingStatus.READING)
        val toastId = viewModel.content().toast!!.id

        viewModel.discardStatusUndo()
        viewModel.onToastAction(toastId)

        assertNull(viewModel.content().toast)
        assertEquals(ReadingStatus.READING, viewModel.content().book.status)
    }

    @Test
    fun discardToast_dropsTheStatusToastAndItsUndo() = viewModelTest {
        val viewModel = viewModel(fixture())
        viewModel.onStatusSelected(ReadingStatus.READING)
        val toastId = viewModel.content().toast!!.id
        assertTrue(handle.keys().any { it.startsWith("undo") })

        viewModel.discardToast()
        viewModel.onToastAction(toastId)

        assertNull(viewModel.content().toast)
        assertFalse(handle.keys().any { it.startsWith("undo") })
        assertEquals(ReadingStatus.READING, viewModel.content().book.status)
    }

    @Test
    fun savedOneQuote_showsLatestSortAndToastOnce() = viewModelTest {
        val fixture = fixture("old")
        fixture.quotes.addQuotes(BOOK, listOf(sampleNewQuote("new")))
        val viewModel = viewModel(fixture, savedIds = listOf("new"))

        assertEquals(BookQuoteSort.LATEST, viewModel.content().quoteSort)
        assertEquals(1, viewModel.content().savedQuoteCount)
        val toast = viewModel.content().toast as BookDetailToast.QuotesSaved
        assertEquals(1, toast.count)
        viewModel.onToastDismissed(toast.id)
        assertNull(viewModel(fixture, savedIds = listOf("new")).content().toast)
    }

    @Test
    fun savedOneQuote_drawsUnderlineOnce() = viewModelTest {
        val fixture = fixture("old", "new")
        val viewModel = viewModel(fixture, savedIds = listOf("new"))
        assertTrue(viewModel.content().isSavedUnderlinePending)

        // 긋기 전에 다시 만들어지면 아직 기다린다.
        assertTrue(viewModel(fixture, savedIds = listOf("new")).content().isSavedUnderlinePending)

        viewModel.onSavedUnderlineStarted()

        assertFalse(viewModel.content().isSavedUnderlinePending)
        assertFalse(viewModel(fixture, savedIds = listOf("new")).content().isSavedUnderlinePending)
    }

    @Test
    fun savedSeveralQuotes_neverDrawUnderlineEvenIfOneIsLeft() = viewModelTest {
        val fixture = fixture("a", "b")
        val viewModel = viewModel(fixture, savedIds = listOf("a", "b"))
        assertFalse(viewModel.content().isSavedUnderlinePending)

        fixture.quotes.deleteQuote("a")

        assertEquals(1, viewModel.content().savedQuoteCount)
        assertFalse(viewModel.content().isSavedUnderlinePending)
    }

    @Test
    fun savedSeveralQuotes_countsOnlyExistingIds() = viewModelTest {
        val fixture = fixture("a", "b", "c")
        val viewModel = viewModel(fixture, savedIds = listOf("a", "b", "missing"))

        assertEquals(2, viewModel.content().savedQuoteCount)
        assertEquals(2, (viewModel.content().toast as BookDetailToast.QuotesSaved).count)
    }

    @Test
    fun savedMissingQuote_isNormalDetail() = viewModelTest {
        val viewModel = viewModel(fixture("a"), savedIds = listOf("missing"))

        assertEquals(0, viewModel.content().savedQuoteCount)
        assertNull(viewModel.content().toast)
    }

    @Test
    fun deleteBook_exitsAsDeletedOnce() = viewModelTest {
        val fixture = fixture("a")
        val viewModel = viewModel(fixture)

        viewModel.onDeleteConfirmed()
        viewModel.onDeleteConfirmed()

        assertEquals(BookDetailExit.DELETED, viewModel.content().exit)
        viewModel.onExitHandled()
        assertEquals(BookDetailUiState.Closed(null), viewModel.uiState.value)
    }

    @Test
    fun missingBook_exitsAsGone() = viewModelTest {
        val viewModel = viewModel(RecordTestFixture(backgroundScope))

        assertEquals(BookDetailUiState.Closed(BookDetailExit.GONE), viewModel.uiState.value)
        viewModel.onExitHandled()
        assertEquals(BookDetailUiState.Closed(null), viewModel.uiState.value)
    }

    @Test
    fun screenChoices_areRestored() = viewModelTest {
        val fixture = fixture("a")
        val viewModel = viewModel(fixture)
        viewModel.onInfoExpandedChange(true)
        viewModel.onOverlayChange(BookDetailOverlay.STATUS)
        viewModel.onQuoteSortSelected(BookQuoteSort.LATEST)

        val restored = viewModel(fixture).content()

        assertTrue(restored.isInfoExpanded)
        assertEquals(BookDetailOverlay.STATUS, restored.overlay)
        assertEquals(BookQuoteSort.LATEST, restored.quoteSort)
    }

    @Test
    fun objectParticle_followsFinalConsonant() {
        assertEquals("을", objectParticle("데미안"))
        assertEquals("를", objectParticle("달빛 서재"))
        assertEquals("를", objectParticle("1984"))
        assertEquals("을", objectParticle("해리 포터 3"))
        assertEquals("을(를)", objectParticle("Demian"))
    }

    @Test
    fun previousStatusAfterAutoFill_clearsFilledDate() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)
        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        viewModel.onToastDismissed(viewModel.content().toast!!.id)

        viewModel.onStatusSelected(ReadingStatus.WANT)

        assertEquals(ReadingStatus.WANT, viewModel.content().book.status)
        assertNull(viewModel.content().book.endDate)
        // 이 변경을 되돌리면 완독과 날짜가 돌아오고, 다시 고르면 또 비운다.
        viewModel.onToastAction(viewModel.content().toast!!.id)
        assertEquals(fixture.time.today(), viewModel.content().book.endDate)
        viewModel.onStatusSelected(ReadingStatus.WANT)
        assertNull(viewModel.content().book.endDate)
    }

    @Test
    fun previousStatusAfterDateWasEdited_keepsEditedDate() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)
        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        val edited = fixture.time.today().minusDays(3)
        fixture.books.saveReview(BOOK, ReadingStatus.FINISHED, null, null, edited, null)

        viewModel.onStatusSelected(ReadingStatus.WANT)

        assertEquals(edited, viewModel.content().book.endDate)
    }

    @Test
    fun anotherStatusBetween_keepsDate() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)
        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        viewModel.onStatusSelected(ReadingStatus.READING)

        viewModel.onStatusSelected(ReadingStatus.WANT)

        assertEquals(fixture.time.today(), viewModel.content().book.endDate)
    }

    private companion object {
        const val BOOK = "book"
    }
}
