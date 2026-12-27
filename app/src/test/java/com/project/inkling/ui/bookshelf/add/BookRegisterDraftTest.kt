package com.project.inkling.ui.bookshelf.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.draft.BookRegisterDraft
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.FakeDraftDao
import com.project.inkling.data.draft.clear
import com.project.inkling.data.draft.memoryDraftStore
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.CoverColor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 직접 등록의 쓰던 내용 복구. ViewModel마다 저장소를 새로 만들어 앱을 다시 켠 상황을 만든다. */
@OptIn(ExperimentalCoroutinesApi::class)
class BookRegisterDraftTest {
    private val dao = FakeDraftDao()

    private fun TestScope.open(
        fixture: RecordTestFixture,
        initialTitle: String = "",
        handle: SavedStateHandle = SavedStateHandle(),
        books: BookRepository = fixture.books,
        store: DraftStore = memoryDraftStore(fixture.time, dao),
    ) = BookRegisterViewModel(
        initialTitle = initialTitle,
        savedStateHandle = handle,
        bookRepository = books,
        bookSearchRepository = FakeSearchRepository(
            outcome = { BookSearchOutcome.Found(listOf(plague)) },
        ),
        draftStore = store,
    ).cancelledAfterTest().also { settle() }

    private val BookRegisterViewModel.title: String
        get() = uiState.value.fields.title.text.toString()

    private suspend fun TestScope.stored(fixture: RecordTestFixture): BookRegisterDraft? =
        memoryDraftStore(fixture.time, dao).read(DraftKey.BookRegister)

    /** 저장 간격이 지나도록 기다린다. */
    private fun TestScope.write(viewModel: BookRegisterViewModel, title: String, author: String) {
        type(viewModel.uiState.value.fields.title, title)
        type(viewModel.uiState.value.fields.author, author)
        waitForSave()
    }

    private fun TestScope.waitForSave() {
        advanceTimeBy(501)
        settle()
    }

    private fun BookRegisterViewModel.kill() = viewModelScope.cancel()

    @Test
    fun reopened_asksAndContinuesWithSameIdAndFilledBook() = runViewModelTest { fixture ->
        val first = open(fixture)
        first.openSearchSheet()
        type(first.uiState.value.searchQuery, "페스트")
        first.submitSearch()
        settle()
        first.onSearchResultSelected(
            (first.uiState.value.search as BookSearchState.Results).books.single().id,
        )
        type(first.uiState.value.fields.pageCount, "100")
        waitForSave()
        first.kill()
        val newBookId = stored(fixture)?.newBookId

        val books = CountingBookRepository(fixture.books)
        val second = open(fixture, initialTitle = "검색어", books = books)
        assertTrue(second.uiState.value.isDraftDialogShown)
        second.continueDraft()
        settle()

        assertFalse(second.uiState.value.isDraftDialogShown)
        assertEquals("페스트", second.title)
        assertEquals("100", second.uiState.value.fields.pageCount.text.toString())
        assertTrue(second.uiState.value.isCoverFetched)
        second.onAddClick()
        advanceTimeBy(200)
        settle()
        assertEquals(newBookId, books.addedBooks.single().id)
        assertEquals(plague.isbn13, books.addedBooks.single().isbn13)
        assertEquals(newBookId, second.uiState.value.addedBookId)
        assertNull(stored(fixture))
    }

    @Test
    fun pickedColor_isRestored() = runViewModelTest { fixture ->
        val first = open(fixture)
        first.pickCoverColor(CoverColor(0x71332D))
        settle()
        waitForSave()
        first.kill()

        val second = open(fixture)
        second.continueDraft()
        settle()

        assertEquals(CoverColor(0x71332D), second.uiState.value.coverColor)
        assertTrue(second.uiState.value.isDirty)
    }

    @Test
    fun startNew_keepsInitialTitle_andUsesNewId() = runViewModelTest { fixture ->
        val first = open(fixture)
        write(first, "쓰던 책", "저자")
        first.kill()
        val oldId = stored(fixture)?.newBookId

        val second = open(fixture, initialTitle = "검색어")
        second.startNewDraft()
        settle()
        assertEquals("검색어", second.title)
        assertNull(stored(fixture))

        write(second, "새 책", "저자")
        assertNotEquals(oldId, stored(fixture)?.newBookId)
    }

    @Test
    fun whileAsking_nothingIsWrittenOrAdded_andRecreatedScreenAsksAgain() =
        runViewModelTest { fixture ->
            val first = open(fixture)
            write(first, "쓰던 책", "저자")
            first.kill()
            val handle = SavedStateHandle()
            val asking = open(fixture, handle = handle)

            write(asking, "다른 글", "다른 저자")
            asking.saveDraftNow()
            assertFalse(asking.uiState.value.canSave)
            asking.onAddClick()
            assertFalse(asking.onBackClick())
            waitForSave()
            assertFalse(asking.uiState.value.isLeaveDialogShown)
            assertEquals(0, fixture.books.observeBookCount().first())
            asking.clear()
            assertEquals("쓰던 책", stored(fixture)?.title)

            assertTrue(open(fixture, handle = handle).uiState.value.isDraftDialogShown)
        }

    @Test
    fun recreatedScreen_restoresWithoutAsking() = runViewModelTest { fixture ->
        val handle = SavedStateHandle()
        val first = open(fixture, handle = handle)
        write(first, "쓰던 책", "저자")
        first.kill()

        val second = open(fixture, handle = handle)

        assertFalse(second.uiState.value.isDraftDialogShown)
        assertEquals("쓰던 책", second.title)
        assertTrue(second.uiState.value.canSave)
    }

    @Test
    fun recreatedEmptyUpperScreen_keepsLowerDraft() = runViewModelTest { fixture ->
        val lowerHandle = SavedStateHandle()
        val upperHandle = SavedStateHandle()
        val store = memoryDraftStore(fixture.time, dao)
        val lower = open(fixture, handle = lowerHandle, store = store)
        write(lower, "아래 책", "저자")
        val upper = open(fixture, handle = upperHandle, store = store)
        lower.kill()
        upper.kill()

        open(fixture, handle = upperHandle).clear()

        assertEquals("아래 책", stored(fixture)?.title)
        assertEquals("아래 책", open(fixture, handle = lowerHandle).title)
    }

    @Test
    fun killedRightAfterAdding_recreatedScreenFinishes_andReopenedScreenDoesNotAsk() =
        runViewModelTest { fixture ->
            val handle = SavedStateHandle()
            val first = open(fixture, handle = handle)
            write(first, "쓰던 책", "저자")
            val rowsBeforeSave = dao.rows.toMap()
            first.onAddClick()
            settle()
            first.kill()
            val addedId = first.uiState.value.addedBookId
            assertNotNull(addedId)

            dao.rows.putAll(rowsBeforeSave)
            assertEquals(addedId, open(fixture, handle = handle).uiState.value.addedBookId)
            assertTrue(dao.rows.isEmpty())

            dao.rows.putAll(rowsBeforeSave)
            assertFalse(open(fixture).uiState.value.isDraftDialogShown)
            assertTrue(dao.rows.isEmpty())
            assertEquals(1, fixture.books.observeBookCount().first())
        }

    @Test
    fun screenDisappearsWhileAdding_leavesNoDraft() = runViewModelTest { fixture ->
        val viewModel = open(fixture, books = CountingBookRepository(fixture.books))
        write(viewModel, "쓰던 책", "저자")

        viewModel.onAddClick()
        settle()
        viewModel.clear()
        assertNotNull(stored(fixture))
        advanceTimeBy(200)
        settle()

        assertEquals(1, fixture.books.observeBookCount().first())
        assertNull(stored(fixture))
    }

    @Test
    fun whileAdding_backIsBlocked() = runViewModelTest { fixture ->
        val viewModel = open(fixture, books = CountingBookRepository(fixture.books))
        write(viewModel, "쓰던 책", "저자")

        viewModel.onAddClick()
        settle()

        assertFalse(viewModel.onBackClick())
        assertFalse(viewModel.uiState.value.isLeaveDialogShown)
        advanceTimeBy(200)
        settle()
        assertNotNull(viewModel.uiState.value.addedBookId)
    }

    @Test
    fun addingStartedUnderLeaveDialog_closesDialogAndBlocksLeaving() =
        runViewModelTest { fixture ->
            val viewModel = open(fixture, books = CountingBookRepository(fixture.books))
            write(viewModel, "쓰던 책", "저자")
            assertFalse(viewModel.onBackClick())
            assertTrue(viewModel.uiState.value.isLeaveDialogShown)

            viewModel.onAddClick()
            settle()

            assertFalse(viewModel.uiState.value.isLeaveDialogShown)
            assertFalse(viewModel.confirmLeave())
            advanceTimeBy(200)
            settle()
            assertNotNull(viewModel.uiState.value.addedBookId)
            assertNull(stored(fixture))
        }

    @Test
    fun leaving_deletesDraft_andClearingKeepsIt() = runViewModelTest { fixture ->
        val cleared = open(fixture)
        type(cleared.uiState.value.fields.title, "마지막 글")
        cleared.clear()
        assertEquals("마지막 글", stored(fixture)?.title)

        val leaving = open(fixture)
        leaving.continueDraft()
        settle()
        assertFalse(leaving.onBackClick())
        assertTrue(leaving.confirmLeave())
        write(leaving, "늦은 글", "")
        leaving.clear()

        assertNull(stored(fixture))
    }

    @Test
    fun backToInitialValues_deletesDraft() = runViewModelTest { fixture ->
        val viewModel = open(fixture, initialTitle = "검색어")
        assertNull(stored(fixture))
        write(viewModel, "검색어 2", "")
        assertNotNull(stored(fixture))

        write(viewModel, "검색어", "")

        assertNull(stored(fixture))
    }
}
