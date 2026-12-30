package com.project.inkling.ui.bookshelf.review

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.draft.memoryDraftStore
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.bookshelf.applySnapshots
import com.project.inkling.ui.bookshelf.viewModelTest
import java.time.LocalDate
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewViewModelTest {
    private val handle = SavedStateHandle()

    private suspend fun TestScope.fixture(): RecordTestFixture {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook(BOOK))
        return fixture
    }

    private fun TestScope.viewModel(fixture: RecordTestFixture) =
        ReviewViewModel(BOOK, handle, fixture.books, fixture.time, memoryDraftStore(fixture.time))

    private fun ReviewViewModel.content() = uiState.value as ReviewUiState.Content

    @Test
    fun libraryBook_showsItsPickedColor() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook(BOOK).copy(coverColor = CoverColor.DEFAULT_MANUAL))

        assertEquals(CoverColor.DEFAULT_MANUAL, viewModel(fixture).content().book.coverColor)
    }

    @Test
    fun statusChips_fillAndClearEndDate() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)

        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        assertEquals(fixture.time.today(), viewModel.content().endDate)
        viewModel.onStatusSelected(ReadingStatus.WANT)

        assertNull(viewModel.content().endDate)
        assertFalse(viewModel.content().hasChanges)
    }

    // 이 화면에는 날짜 칸이 있어 완독을 다시 눌러도 일부러 비운 날짜를 채우지 않는다.
    @Test
    fun finishedAgain_keepsEmptyEndDate() = viewModelTest {
        val fixture = fixture()
        fixture.books.saveReview(BOOK, ReadingStatus.FINISHED, null, null, null, null)
        val viewModel = viewModel(fixture)

        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        assertNull(viewModel.content().endDate)
        viewModel.onStatusSelected(ReadingStatus.READING)
        viewModel.onStatusSelected(ReadingStatus.FINISHED)

        assertNull(viewModel.content().endDate)
        assertFalse(viewModel.content().hasChanges)
    }

    @Test
    fun endDateChosenByUser_isKept() = viewModelTest {
        val viewModel = viewModel(fixture())
        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        viewModel.onDateSelected(DateTarget.END, LocalDate.of(2026, 12, 1))

        viewModel.onStatusSelected(ReadingStatus.READING)

        assertEquals(LocalDate.of(2026, 12, 1), viewModel.content().endDate)
    }

    @Test
    fun revertingEveryField_closesWithoutAsking() = viewModelTest {
        val viewModel = viewModel(fixture())
        viewModel.content().review.setTextAndPlaceCursorAtEnd("감상")
        applySnapshots()
        viewModel.onStarsChange(3)
        assertTrue(viewModel.content().hasChanges)

        viewModel.content().review.setTextAndPlaceCursorAtEnd("  ")
        applySnapshots()
        viewModel.onStarsChange(0)
        viewModel.onCloseRequest()

        assertEquals(ReviewUiState.Closed(false), viewModel.uiState.value)
    }

    @Test
    fun closeWithChanges_asksFirst() = viewModelTest {
        val viewModel = viewModel(fixture())
        viewModel.onStarsChange(5)

        viewModel.onCloseRequest()
        assertEquals(ReviewDialog.ExitConfirm, viewModel.content().dialog)
        viewModel.onDialogDismissed()
        assertNull(viewModel.content().dialog)
    }

    @Test
    fun draft_isRestoredWithoutReloadingBookValues() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)
        viewModel.content().review.setTextAndPlaceCursorAtEnd("쓰던 글")
        applySnapshots()
        viewModel.onStarsChange(7)
        viewModel.onStatusSelected(ReadingStatus.READING)
        viewModel.onDateSelected(DateTarget.START, LocalDate.of(2026, 12, 1))
        viewModel.onDateClick(DateTarget.END)

        val restored = viewModel(fixture).content()

        assertEquals("쓰던 글", restored.review.text.toString())
        assertEquals(7, restored.stars)
        assertEquals(ReadingStatus.READING, restored.status)
        assertEquals(LocalDate.of(2026, 12, 1), restored.startDate)
        assertEquals(DateTarget.END, (restored.dialog as ReviewDialog.DatePicker).target)
    }

    @Test
    fun save_storesValuesAndCloses() = viewModelTest {
        val fixture = fixture()
        val viewModel = viewModel(fixture)
        viewModel.onStarsChange(9)
        viewModel.content().review.setTextAndPlaceCursorAtEnd("좋았다")
        applySnapshots()

        viewModel.onSaveClick()
        viewModel.onSaveClick()

        val saved = fixture.books.getBook(BOOK)!!
        assertEquals(9, saved.rating)
        assertEquals("좋았다", saved.review)
        assertEquals(ReviewUiState.Closed(false), viewModel.uiState.value)
        viewModel.onClosed()
        assertEquals(ReviewUiState.Closed(true), viewModel(fixture).uiState.value)
    }

    @Test
    fun invalidPeriod_isShownAndStays() = viewModelTest {
        val viewModel = viewModel(fixture())
        viewModel.onDateSelected(DateTarget.START, LocalDate.of(2026, 12, 2))
        viewModel.onDateSelected(DateTarget.END, LocalDate.of(2026, 12, 1))

        viewModel.onSaveClick()

        assertEquals(ReviewError.INVALID_PERIOD, viewModel.content().error)
        assertFalse(viewModel.content().isSaving)
    }

    @Test
    fun missingBook_closes() = viewModelTest {
        val viewModel = viewModel(RecordTestFixture(backgroundScope))

        assertEquals(ReviewUiState.Closed(false), viewModel.uiState.value)
    }

    @Test
    fun closeAfterClosed_doesNotCloseAgain() = viewModelTest {
        val viewModel = viewModel(fixture())
        viewModel.onCloseRequest()
        viewModel.onClosed()

        viewModel.onCloseRequest()
        viewModel.onExitConfirmed()

        assertEquals(ReviewUiState.Closed(true), viewModel.uiState.value)
    }

    private companion object {
        const val BOOK = "book"
    }
}
