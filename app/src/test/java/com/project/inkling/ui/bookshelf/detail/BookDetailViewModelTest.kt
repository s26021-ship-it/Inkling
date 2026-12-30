package com.project.inkling.ui.bookshelf.detail

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.DeleteResult
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.Quote
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.bookshelf.collect
import com.project.inkling.ui.bookshelf.viewModelTest
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
        books: BookRepository = fixture.books,
        quotes: QuoteRepository = fixture.quotes,
    ): BookDetailViewModel {
        val viewModel = BookDetailViewModel(
            bookId = BOOK,
            savedQuoteIds = SavedQuoteIds(savedIds),
            savedStateHandle = handle,
            bookRepository = books,
            quoteRepository = quotes,
            currentTime = fixture.time,
        )
        collect(viewModel.uiState)
        return viewModel
    }

    private fun BookDetailViewModel.content() = uiState.value as BookDetailUiState.Content

    @Test
    fun libraryBook_showsItsPickedColor() = viewModelTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook(BOOK).copy(coverColor = CoverColor.DEFAULT_MANUAL))

        assertEquals(CoverColor.DEFAULT_MANUAL, viewModel(fixture).content().book.coverColor)
    }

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
    fun savedSeveralQuotes_countsOneAfterDeletingTheOther() = viewModelTest {
        val fixture = fixture("a", "b")
        val viewModel = viewModel(fixture, savedIds = listOf("a", "b"))
        assertEquals(2, viewModel.content().savedQuoteCount)

        fixture.quotes.deleteQuote("a")

        assertEquals(1, viewModel.content().savedQuoteCount)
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
    fun finishedAgain_fillsEmptyEndDateAndUndoEmptiesIt() = viewModelTest {
        val fixture = fixture()
        fixture.saveFinished()
        val viewModel = viewModel(fixture)

        assertTrue(viewModel.changesRecord(ReadingStatus.FINISHED))
        viewModel.onStatusSelected(ReadingStatus.FINISHED)

        assertEquals(fixture.time.today(), viewModel.content().book.endDate)
        val toast = viewModel.content().toast as BookDetailToast.StatusChanged
        assertTrue(toast.isOnlyEndDateFilled)
        viewModel.onToastAction(toast.id)
        assertEquals(ReadingStatus.FINISHED, viewModel.content().book.status)
        assertNull(viewModel.content().book.endDate)
    }

    @Test
    fun finishedRepeatedly_keepsFilledDateAndItsToast() = viewModelTest {
        val fixture = fixture()
        fixture.saveFinished()
        val viewModel = viewModel(fixture)
        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        val firstToast = viewModel.content().toast

        assertFalse(viewModel.changesRecord(ReadingStatus.FINISHED))
        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        viewModel.onStatusSelected(ReadingStatus.FINISHED)

        assertEquals(fixture.time.today(), viewModel.content().book.endDate)
        assertEquals(firstToast, viewModel.content().toast)
        // 상태를 바꾸며 채운 날짜가 아니므로 다른 상태를 골라도 지우지 않는다.
        viewModel.onStatusSelected(ReadingStatus.WANT)
        assertEquals(fixture.time.today(), viewModel.content().book.endDate)
        viewModel.onStatusSelected(ReadingStatus.FINISHED)
        assertEquals(fixture.time.today(), viewModel.content().book.endDate)
    }

    @Test
    fun finishedAgain_withDateOrFutureStart_changesNothing() = viewModelTest {
        val fixture = fixture()
        val today = fixture.time.today()
        val viewModel = viewModel(fixture)
        val periods = listOf(null to today.minusDays(3), today.plusDays(1) to null)

        periods.forEach { (startDate, endDate) ->
            fixture.saveFinished(startDate = startDate, endDate = endDate)

            assertFalse(viewModel.changesRecord(ReadingStatus.FINISHED))
            viewModel.onStatusSelected(ReadingStatus.FINISHED)

            assertEquals(endDate, viewModel.content().book.endDate)
            assertNull(viewModel.content().toast)
        }
    }

    private suspend fun RecordTestFixture.saveFinished(
        startDate: LocalDate? = null,
        endDate: LocalDate? = null,
    ) = books.saveReview(BOOK, ReadingStatus.FINISHED, null, startDate, endDate, null)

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

    @Test
    fun secondStatusWhileTheFirstRuns_undoesToTheFirst() = viewModelTest {
        val fixture = fixture()
        val books = LateResultBookRepository(fixture.books)
        val viewModel = viewModel(fixture, books = books)

        viewModel.onStatusSelected(ReadingStatus.READING)
        viewModel.onStatusSelected(ReadingStatus.STOPPED)
        books.firstResultGate.complete(Unit)

        assertEquals(ReadingStatus.STOPPED, viewModel.content().book.status)
        val toast = viewModel.content().toast as BookDetailToast.StatusChanged
        assertEquals(ReadingStatus.STOPPED, toast.status)
        viewModel.onToastAction(toast.id)
        assertEquals(ReadingStatus.READING, viewModel.content().book.status)
    }

    @Test
    fun firstStatusChosenAgainWhileChanging_comesBackToIt() = viewModelTest {
        val fixture = fixture()
        val books = HeldBookRepository(fixture.books)
        val viewModel = viewModel(fixture, books = books)

        viewModel.onStatusSelected(ReadingStatus.READING)
        viewModel.onStatusSelected(ReadingStatus.READING)
        viewModel.onStatusSelected(ReadingStatus.WANT)
        books.gate.complete(Unit)

        assertEquals(listOf(ReadingStatus.READING, ReadingStatus.WANT), books.changes)
        assertEquals(ReadingStatus.WANT, viewModel.content().book.status)
    }

    @Test
    fun leavingToEditWhileChanging_dropsTheUndoOfThatChange() = viewModelTest {
        val fixture = fixture()
        val books = HeldBookRepository(fixture.books)
        val viewModel = viewModel(fixture, books = books)

        viewModel.onStatusSelected(ReadingStatus.READING)
        viewModel.discardStatusUndo()
        books.gate.complete(Unit)

        assertEquals(ReadingStatus.READING, viewModel.content().book.status)
        assertNull(viewModel.content().toast)
    }

    @Test
    fun quotesGoneBeforeDeleteReturns_keepsTheContent() = deletionKeepsTheContent(
        listOf(ObservedRecords::removeQuotes, ObservedRecords::removeBook),
    )

    @Test
    fun bookGoneBeforeDeleteReturns_keepsTheContent() = deletionKeepsTheContent(
        listOf(ObservedRecords::removeBook, ObservedRecords::removeQuotes),
    )

    private fun deletionKeepsTheContent(
        notifications: List<(ObservedRecords) -> Unit>,
    ) = viewModelTest {
        val fixture = fixture("a", "b")
        val records = ObservedRecords(
            shownBook = MutableStateFlow(fixture.books.getBook(BOOK)),
            shownQuotes = MutableStateFlow(fixture.quotes.observeBookQuotes(BOOK).first()),
        )
        val books = NotifyingBookRepository(fixture.books, records)
        val quotes = object : QuoteRepository by fixture.quotes {
            override fun observeBookQuotes(bookId: String, sort: BookQuoteSort) =
                records.shownQuotes
        }
        val viewModel = viewModel(fixture, books = books, quotes = quotes)
        val contentBefore = viewModel.content()

        viewModel.onDeleteConfirmed()
        notifications.forEach { notify ->
            notify(records)
            assertEquals(contentBefore, viewModel.content())
        }
        books.deleteGate.complete(Unit)

        // 이동할 때까지 지우기 전의 내용을 보인다.
        assertEquals(contentBefore.copy(exit = BookDetailExit.DELETED), viewModel.content())
        viewModel.onExitHandled()
        assertEquals(BookDetailUiState.Closed(null), viewModel.uiState.value)
    }

    private class ObservedRecords(
        val shownBook: MutableStateFlow<Book?>,
        val shownQuotes: MutableStateFlow<List<Quote>>,
    ) {
        fun removeBook() {
            shownBook.value = null
        }

        fun removeQuotes() {
            shownQuotes.value = emptyList()
        }
    }

    /** DB처럼 지운 결과가 관찰자에게 먼저 가고 [deleteBook]은 나중에 돌아온다. */
    private class NotifyingBookRepository(
        private val memory: BookRepository,
        private val records: ObservedRecords,
    ) : BookRepository by memory {
        val deleteGate = CompletableDeferred<Unit>()

        override fun observeBook(bookId: String) = records.shownBook

        override suspend fun deleteBook(bookId: String): DeleteResult {
            deleteGate.await()
            return DeleteResult.Deleted
        }
    }

    /** DB처럼 상태 변경이 바로 끝나지 않는다. 문이 열리기 전의 변경은 모두 기다린다. */
    private class HeldBookRepository(
        private val memory: BookRepository,
    ) : BookRepository by memory {
        val gate = CompletableDeferred<Unit>()
        val changes = mutableListOf<ReadingStatus>()

        override suspend fun changeReadingStatus(
            bookId: String,
            status: ReadingStatus,
        ): ReadingRecord? {
            changes += status
            gate.await()
            return memory.changeReadingStatus(bookId, status)
        }
    }

    /** 첫 변경은 저장되었지만 그 결과가 문이 열린 뒤에야 돌아온다. */
    private class LateResultBookRepository(
        private val memory: BookRepository,
    ) : BookRepository by memory {
        val firstResultGate = CompletableDeferred<Unit>()
        private var isFirst = true

        override suspend fun changeReadingStatus(
            bookId: String,
            status: ReadingStatus,
        ): ReadingRecord? {
            val waitsForGate = isFirst
            isFirst = false
            val previous = memory.changeReadingStatus(bookId, status)
            if (waitsForGate) firstResultGate.await()
            return previous
        }
    }

    private companion object {
        const val BOOK = "book"
    }
}
