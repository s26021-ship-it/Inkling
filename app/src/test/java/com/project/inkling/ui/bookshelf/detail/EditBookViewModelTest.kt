package com.project.inkling.ui.bookshelf.detail

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.ui.bookshelf.applySnapshots
import com.project.inkling.ui.bookshelf.viewModelTest
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditBookViewModelTest {
    private val handle = SavedStateHandle()

    private suspend fun TestScope.fixture(
        source: BookSource = BookSource.LIBRARY,
    ): RecordTestFixture {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(
            sampleNewBook(BOOK).copy(
                source = source,
                coverUrl = "https://example.com/cover".takeIf { source == BookSource.LIBRARY },
                coverColor = CoverColor.DEFAULT_MANUAL.takeIf { source == BookSource.MANUAL },
            ),
        )
        return fixture
    }

    private fun viewModel(fixture: RecordTestFixture) =
        EditBookViewModel(BOOK, handle, fixture.books)

    private fun EditBookViewModel.content() = uiState.value as EditBookUiState.Content

    @Test
    fun revertingToOriginal_hasNoChanges() = viewModelTest {
        val viewModel = viewModel(fixture())
        val fields = viewModel.content().fields

        fields.title.setTextAndPlaceCursorAtEnd("다른 제목")
        applySnapshots()
        assertTrue(viewModel.content().hasChanges)
        fields.title.setTextAndPlaceCursorAtEnd(" $BOOK ")
        fields.pageCount.setTextAndPlaceCursorAtEnd("0")
        applySnapshots()

        assertFalse(viewModel.content().hasChanges)
        viewModel.onCloseRequest()
        assertEquals(EditBookUiState.Closed(false), viewModel.uiState.value)
    }

    @Test
    fun blankTitle_cannotBeSaved() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)

        viewModel.content().fields.title.setTextAndPlaceCursorAtEnd("  ")
        applySnapshots()
        viewModel.onSaveClick()

        assertFalse(viewModel.content().canSave)
        assertEquals(BOOK, fixture.books.getBook(BOOK)?.title)
    }

    @Test
    fun manualBook_requiresAuthor() = viewModelTest {
        val viewModel = viewModel(fixture(BookSource.MANUAL))

        viewModel.content().fields.author.setTextAndPlaceCursorAtEnd("")
        applySnapshots()

        assertFalse(viewModel.content().canSave)
    }

    @Test
    fun save_trimsTextAndKeepsDownloadedCover() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)
        val fields = viewModel.content().fields
        fields.title.setTextAndPlaceCursorAtEnd(" 새 제목 ")
        fields.publisher.setTextAndPlaceCursorAtEnd("  ")
        fields.publishYear.setTextAndPlaceCursorAtEnd("2000")
        fields.pageCount.setTextAndPlaceCursorAtEnd("0")
        applySnapshots()

        viewModel.onSaveClick()

        val saved = fixture.books.getBook(BOOK)!!
        assertEquals("새 제목", saved.title)
        assertNull(saved.publisher)
        assertEquals(2000, saved.publishYear)
        assertNull(saved.pageCount)
        assertEquals("https://example.com/cover", saved.coverUrl)
        assertNull(saved.coverColor)
    }

    @Test
    fun libraryBook_showsItsPickedColor_andKeepsItOnSave() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook(BOOK).copy(coverColor = CoverColor.DEFAULT_MANUAL))
        val viewModel = viewModel(fixture)
        assertEquals(CoverColor.DEFAULT_MANUAL, viewModel.content().coverColor)
        assertFalse(viewModel.content().hasLibraryCover)

        viewModel.content().fields.title.setTextAndPlaceCursorAtEnd("새 제목")
        applySnapshots()
        viewModel.onSaveClick()

        val saved = fixture.books.getBook(BOOK)!!
        assertEquals("새 제목", saved.title)
        assertEquals(CoverColor.DEFAULT_MANUAL, saved.coverColor)
    }

    @Test
    fun coverGuide_knowsWhetherTheLibraryHasACover() = viewModelTest {
        assertTrue(viewModel(fixture()).content().hasLibraryCover)
    }

    @Test
    fun manualColor_isSavedOnlyWhenChanged() = viewModelTest {
        val fixture = fixture(BookSource.MANUAL)
        val viewModel = viewModel(fixture)

        viewModel.onColorSelected(CoverColor(0x123456))
        assertTrue(viewModel.content().hasChanges)
        viewModel.onColorSelected(CoverColor.DEFAULT_MANUAL)
        assertFalse(viewModel.content().hasChanges)
        viewModel.onColorSelected(CoverColor(0x123456))
        viewModel.onSaveClick()

        assertEquals(CoverColor(0x123456), fixture.books.getBook(BOOK)?.coverColor)
    }

    @Test
    fun draftAndExitDialog_areRestored() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)
        viewModel.content().fields.title.setTextAndPlaceCursorAtEnd("")
        applySnapshots()
        viewModel.onCloseRequest()

        val restored = viewModel(fixture).content()

        assertEquals("", restored.fields.title.text.toString())
        assertEquals(EditBookDialog.EXIT_CONFIRM, restored.dialog)
    }

    @Test
    fun closeAfterClosed_doesNotCloseAgain() = viewModelTest {
        val viewModel = viewModel(fixture())
        viewModel.onCloseRequest()
        viewModel.onClosed()

        viewModel.onCloseRequest()
        viewModel.onExitConfirmed()

        assertEquals(EditBookUiState.Closed(true), viewModel.uiState.value)
    }

    @Test
    fun storedZeroNumbers_areNotChanges() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook(BOOK).copy(publishYear = 0, pageCount = 0))

        assertFalse(viewModel(fixture).content().hasChanges)
    }

    private companion object {
        const val BOOK = "book"
    }
}
