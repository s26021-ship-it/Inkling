package com.project.inkling.ui.bookshelf.review

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.FakeDraftDao
import com.project.inkling.data.draft.ReviewDraft
import com.project.inkling.data.draft.clear
import com.project.inkling.data.draft.memoryDraftStore
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.SaveReviewResult
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.domain.Book
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.bookshelf.applySnapshots
import com.project.inkling.ui.bookshelf.viewModelTest
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 감상 기록의 쓰던 내용 복구. ViewModel마다 저장소를 새로 만들어 앱을 다시 켠 상황을 만든다. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReviewDraftTest {
    private val dao = FakeDraftDao()

    private suspend fun TestScope.fixture(): RecordTestFixture {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook(BOOK))
        return fixture
    }

    private fun TestScope.open(
        fixture: RecordTestFixture,
        handle: SavedStateHandle = SavedStateHandle(),
        books: BookRepository = fixture.books,
        store: DraftStore = memoryDraftStore(fixture.time, dao),
    ) = ReviewViewModel(BOOK, handle, books, fixture.time, store)

    private fun ReviewViewModel.content() = uiState.value as ReviewUiState.Content

    private fun TestScope.write(viewModel: ReviewViewModel, text: String) {
        viewModel.content().review.setTextAndPlaceCursorAtEnd(text)
        settle()
    }

    private fun TestScope.settle() {
        applySnapshots()
        advanceUntilIdle()
    }

    private suspend fun TestScope.stored(fixture: RecordTestFixture): ReviewDraft? =
        memoryDraftStore(fixture.time, dao).read(DraftKey.review(BOOK))

    private fun ReviewViewModel.kill() = viewModelScope.cancel()

    private suspend fun RecordTestFixture.saveReview(rating: Int?, review: String?) =
        books.saveReview(BOOK, ReadingStatus.WANT, rating, null, null, review)

    @Test
    fun reopened_asksAndContinues() = viewModelTest {
        val fixture = fixture()
        val first = open(fixture)
        write(first, "쓰던 감상")
        first.onStarsChange(7)
        first.onStatusSelected(ReadingStatus.FINISHED)
        first.onDateSelected(DateTarget.START, LocalDate.of(2026, 12, 1))
        settle()
        first.kill()

        val second = open(fixture)
        assertEquals(ReviewDialog.DraftRestore, second.content().dialog)
        assertEquals("", second.content().review.text.toString())
        second.continueDraft()
        settle()

        with(second.content()) {
            assertNull(dialog)
            assertEquals("쓰던 감상", review.text.toString())
            assertEquals(7, stars)
            assertEquals(ReadingStatus.FINISHED, status)
            assertEquals(LocalDate.of(2026, 12, 1), startDate)
            assertEquals(fixture.time.today(), endDate)
            assertTrue(hasChanges)
        }
        // 저절로 채운 끝난 날이라 상태를 되돌리면 비운다.
        second.onStatusSelected(ReadingStatus.WANT)
        assertNull(second.content().endDate)
    }

    @Test
    fun continued_untouchedFieldsUseCurrentBook() = viewModelTest {
        val fixture = fixture()
        fixture.saveReview(rating = 4, review = null)
        val first = open(fixture)
        write(first, "쓰던 감상")
        first.kill()
        fixture.saveReview(rating = 9, review = null)

        val second = open(fixture)
        second.continueDraft()
        settle()

        assertEquals("쓰던 감상", second.content().review.text.toString())
        assertEquals(9, second.content().stars)
    }

    @Test
    fun draftSameAsSavedReview_isDeletedWithoutAsking() = viewModelTest {
        val fixture = fixture()
        val first = open(fixture)
        write(first, "쓰던 감상")
        first.kill()
        fixture.saveReview(rating = null, review = "쓰던 감상")

        val second = open(fixture)

        assertNull(second.content().dialog)
        assertNull(stored(fixture))
    }

    @Test
    fun startNew_deletesDraftAndKeepsBookValues() = viewModelTest {
        val fixture = fixture()
        fixture.saveReview(rating = 4, review = "저장한 감상")
        val first = open(fixture)
        write(first, "고치던 감상")
        first.kill()

        val second = open(fixture)
        second.startNewDraft()
        settle()

        assertEquals("저장한 감상", second.content().review.text.toString())
        assertFalse(second.content().hasChanges)
        assertNull(stored(fixture))
    }

    @Test
    fun whileAsking_nothingIsWrittenOrSaved_andRecreatedScreenAsksAgain() = viewModelTest {
        val fixture = fixture()
        val first = open(fixture)
        write(first, "쓰던 감상")
        first.kill()
        val handle = SavedStateHandle()
        val asking = open(fixture, handle)

        write(asking, "다른 글")
        asking.saveDraftNow()
        asking.onSaveClick()
        asking.onCloseRequest()
        settle()
        assertEquals(ReviewDialog.DraftRestore, asking.content().dialog)
        assertNull(fixture.books.getBook(BOOK)?.review)
        asking.clear()
        assertEquals("쓰던 감상", stored(fixture)?.written?.review)

        assertEquals(ReviewDialog.DraftRestore, open(fixture, handle).content().dialog)
    }

    @Test
    fun recreatedScreen_restoresWithoutAsking() = viewModelTest {
        val fixture = fixture()
        val handle = SavedStateHandle()
        val first = open(fixture, handle)
        write(first, "쓰던 감상")
        first.kill()

        val second = open(fixture, handle)

        assertNull(second.content().dialog)
        assertEquals("쓰던 감상", second.content().review.text.toString())
    }

    @Test
    fun clearingSavedReview_isKeptAsDraft() = viewModelTest {
        val fixture = fixture()
        fixture.saveReview(rating = null, review = "저장한 감상")
        val viewModel = open(fixture)

        write(viewModel, "")

        assertNotNull(stored(fixture))
        write(viewModel, "저장한 감상")
        assertNull(stored(fixture))
    }

    @Test
    fun saved_leavesNoDraft_evenIfScreenDisappearsWhileSaving() = viewModelTest {
        val fixture = fixture()
        val gate = CompletableDeferred<Unit>()
        val slowBooks = object : BookRepository by fixture.books {
            override suspend fun saveReview(
                bookId: String,
                status: ReadingStatus,
                rating: Int?,
                startDate: LocalDate?,
                endDate: LocalDate?,
                review: String?,
            ): SaveReviewResult {
                gate.await()
                return fixture.books
                    .saveReview(bookId, status, rating, startDate, endDate, review)
            }
        }
        val viewModel = open(fixture, books = slowBooks)
        write(viewModel, "쓰던 감상")

        viewModel.onSaveClick()
        viewModel.clear()
        assertNotNull(stored(fixture))
        gate.complete(Unit)
        settle()

        assertEquals("쓰던 감상", fixture.books.getBook(BOOK)?.review)
        assertNull(stored(fixture))
    }

    @Test
    fun invalidPeriod_keepsDraft() = viewModelTest {
        val fixture = fixture()
        val viewModel = open(fixture)
        viewModel.onDateSelected(DateTarget.START, LocalDate.of(2026, 12, 2))
        viewModel.onDateSelected(DateTarget.END, LocalDate.of(2026, 12, 1))

        viewModel.onSaveClick()
        settle()

        assertNotNull(stored(fixture))
    }

    @Test
    fun leaving_deletesDraft_andLateWritesDoNotReviveIt() = viewModelTest {
        val fixture = fixture()
        val viewModel = open(fixture)
        write(viewModel, "쓰던 감상")
        val review = viewModel.content().review

        viewModel.onCloseRequest()
        viewModel.onExitConfirmed()
        review.setTextAndPlaceCursorAtEnd("늦은 글")
        settle()
        viewModel.clear()

        assertNull(stored(fixture))
    }

    @Test
    fun closedWhileLoading_keepsDraft() = viewModelTest {
        val fixture = fixture()
        val first = open(fixture)
        write(first, "쓰던 감상")
        first.kill()
        val gate = CompletableDeferred<Unit>()
        val slowBooks = object : BookRepository by fixture.books {
            override suspend fun getBook(bookId: String): Book? {
                gate.await()
                return fixture.books.getBook(bookId)
            }
        }

        val store = memoryDraftStore(fixture.time, dao)
        val second = open(fixture, books = slowBooks, store = store)
        second.onCloseRequest()
        // 닫은 화면이 내용을 붙잡고 있지 않다.
        assertNotNull(store.read(DraftKey.review(BOOK)))
        gate.complete(Unit)
        settle()
        second.clear()

        assertEquals("쓰던 감상", stored(fixture)?.written?.review)
    }

    @Test
    fun failedDraftRead_closingWithoutChanges_keepsDraft() = viewModelTest {
        val fixture = fixture()
        val first = open(fixture)
        write(first, "쓰던 감상")
        first.kill()
        dao.isFailing = true
        val second = open(fixture)
        settle()
        assertNull(second.content().dialog)
        dao.isFailing = false

        second.onCloseRequest()
        settle()

        assertEquals("쓰던 감상", stored(fixture)?.written?.review)
    }

    @Test
    fun recreatedUnchangedUpperScreen_keepsLowerDraft() = viewModelTest {
        val fixture = fixture()
        val upperHandle = SavedStateHandle()
        val store = memoryDraftStore(fixture.time, dao)
        val lower = open(fixture, store = store)
        write(lower, "아래 감상")
        val upper = open(fixture, upperHandle, store = store)
        settle()
        lower.kill()
        upper.kill()

        val recreated = open(fixture, upperHandle)
        settle()
        recreated.onCloseRequest()
        settle()

        assertEquals("아래 감상", stored(fixture)?.written?.review)
    }

    @Test
    fun missingBook_deletesDraft() = viewModelTest {
        val fixture = fixture()
        val first = open(fixture)
        write(first, "쓰던 감상")
        first.kill()
        fixture.books.deleteBook(BOOK)

        val second = open(fixture)

        assertEquals(ReviewUiState.Closed(false), second.uiState.value)
        assertNull(stored(fixture))
    }

    private companion object {
        const val BOOK = "book"
    }
}
