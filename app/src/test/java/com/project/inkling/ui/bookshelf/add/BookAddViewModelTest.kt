package com.project.inkling.ui.bookshelf.add

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.domain.BookSearchOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookAddViewModelTest {
    private fun TestScope.createViewModel(
        books: BookRepository,
        search: FakeSearchRepository,
        isSelecting: Boolean = false,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = BookAddViewModel(isSelecting, handle, books, search)
        .cancelledAfterTest()
        .also { settle() }

    private fun BookAddViewModel.results() = uiState.value.search as BookSearchState.Results

    private fun TestScope.searchFor(viewModel: BookAddViewModel, query: String) {
        type(viewModel.uiState.value.query, query)
        advanceTimeBy(400)
        settle()
    }

    @Test
    fun oneCharacter_isNotSearched_twoAreSearchedAfter400Millis() = runViewModelTest { fixture ->
        val search = FakeSearchRepository()
        val viewModel = createViewModel(fixture.books, search)

        searchFor(viewModel, " 데 ")
        assertEquals(emptyList<String>(), search.queries)

        type(viewModel.uiState.value.query, "데미")
        advanceTimeBy(399)
        settle()
        assertEquals(emptyList<String>(), search.queries)

        advanceTimeBy(1)
        settle()
        assertEquals(listOf("데미"), search.queries)
        assertEquals("데미", viewModel.results().query)
    }

    @Test
    fun searchKey_requestsAtOnce_andDoesNotRequestAgain() = runViewModelTest { fixture ->
        val search = FakeSearchRepository()
        val viewModel = createViewModel(fixture.books, search)

        type(viewModel.uiState.value.query, "데")
        viewModel.submitSearch()
        settle()
        assertEquals(listOf("데"), search.queries)

        type(viewModel.uiState.value.query, "데미")
        viewModel.submitSearch()
        settle()
        advanceTimeBy(1_000)
        viewModel.submitSearch()
        settle()
        assertEquals(listOf("데", "데미"), search.queries)
    }

    @Test
    fun lateResponseOfOldQuery_isIgnored() = runViewModelTest { fixture ->
        val search = FakeSearchRepository(
            outcome = { query ->
                BookSearchOutcome.Found(listOf(if (query == "데미") demian else plague))
            },
            delays = mapOf("데미" to 1_000),
        )
        val viewModel = createViewModel(fixture.books, search)

        searchFor(viewModel, "데미")
        searchFor(viewModel, "페스트")
        advanceTimeBy(2_000)
        settle()

        assertEquals("페스트", viewModel.results().query)
        assertEquals("페스트", viewModel.results().books.single().result.title)
    }

    @Test
    fun shortQuery_clearsResults_andOldNoResultIsNotShownForNewQuery() = runViewModelTest { fixture ->
        val search = FakeSearchRepository(outcome = { BookSearchOutcome.Found(emptyList()) })
        val viewModel = createViewModel(fixture.books, search)

        searchFor(viewModel, "달빛")
        assertEquals(BookSearchState.NoResults("달빛"), viewModel.uiState.value.search)

        type(viewModel.uiState.value.query, "달빛 서")
        assertEquals(BookSearchState.Idle, viewModel.uiState.value.search)

        type(viewModel.uiState.value.query, "달")
        advanceTimeBy(1_000)
        assertEquals(BookSearchState.Idle, viewModel.uiState.value.search)
    }

    @Test
    fun unavailable_isNotAnEmptyResult() = runViewModelTest { fixture ->
        val search = FakeSearchRepository(outcome = { BookSearchOutcome.Unavailable })
        val viewModel = createViewModel(fixture.books, search)

        searchFor(viewModel, "데미안")

        assertEquals(BookSearchState.Unavailable("데미안"), viewModel.uiState.value.search)
    }

    @Test
    fun repeatedAdd_savesOnce_staysAndShowsToast() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val viewModel = createViewModel(books, FakeSearchRepository())
        searchFor(viewModel, "데미안")
        val found = viewModel.results().books.single()

        viewModel.onBookAction(found.id)
        viewModel.onBookAction(found.id)
        advanceTimeBy(100)
        settle()

        assertEquals(1, books.addedBooks.size)
        assertEquals(found.id, viewModel.results().books.single().shelfBookId)
        assertNull(viewModel.uiState.value.selectedBookId)
        val firstToastId = viewModel.uiState.value.toastId!!

        viewModel.onToastDismissed(firstToastId)
        assertNull(viewModel.uiState.value.toastId)
    }

    @Test
    fun alreadyAddedResult_isSuccess() = runViewModelTest { fixture ->
        val viewModel = createViewModel(fixture.books, FakeSearchRepository())
        searchFor(viewModel, "데미안")
        val found = viewModel.results().books.single()
        // 같은 id가 이미 있지만 판이 달라 "책장에 있음"으로 보이지 않는 경우다.
        fixture.books.addBook(sampleNewBook(found.id, title = "다른 책"))
        settle()

        viewModel.onBookAction(found.id)
        advanceTimeBy(1)
        settle()

        assertTrue(viewModel.uiState.value.toastId != null)
    }

    @Test
    fun selectingMode_returnsShelfBookId_orAddsAndReturnsNewId() = runViewModelTest { fixture ->
        fixture.books.addBook(
            sampleNewBook("shelf", title = "데미안", author = "헤르만 헤세")
                .copy(publisher = "민음사"),
        )
        val books = CountingBookRepository(fixture.books)
        val search = FakeSearchRepository(
            outcome = { BookSearchOutcome.Found(listOf(demian, plague)) },
        )
        val viewModel = createViewModel(books, search, isSelecting = true)
        searchFor(viewModel, "데미안")
        val (onShelf, new) = viewModel.results().books

        viewModel.onBookAction(onShelf.id)
        settle()
        assertEquals("shelf", viewModel.uiState.value.selectedBookId)
        assertEquals(0, books.addedBooks.size)
        viewModel.onSelectionConsumed()

        val again = createViewModel(books, search, isSelecting = true)
        searchFor(again, "데미안")
        val notOnShelf = again.results().books[1]
        again.onBookAction(notOnShelf.id)
        advanceTimeBy(100)
        settle()
        assertEquals(notOnShelf.id, again.uiState.value.selectedBookId)
        assertNull(again.uiState.value.toastId)
        assertNotEquals(onShelf.id, new.id)
        assertEquals(2, fixture.books.observeBookCount().first())
    }

    @Test
    fun queryAndResultIds_surviveRestore() = runViewModelTest { fixture ->
        val handle = SavedStateHandle()
        val search = FakeSearchRepository(
            outcome = { BookSearchOutcome.Found(listOf(demian, demian, plague)) },
        )
        val viewModel = createViewModel(fixture.books, search, handle = handle)
        searchFor(viewModel, "데미안")
        val ids = viewModel.results().books.map { found -> found.id }

        val restored = createViewModel(fixture.books, search, handle = handle)
        advanceTimeBy(400)
        settle()

        assertEquals("데미안", restored.uiState.value.query.text.toString())
        assertEquals(ids, restored.results().books.map { found -> found.id })
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun resultsThatDifferOnlyInUnlistedFields_haveDistinctIds() = runViewModelTest { fixture ->
        val search = FakeSearchRepository(
            outcome = {
                BookSearchOutcome.Found(
                    listOf(
                        demian,
                        demian.copy(pageCount = 240),
                        demian.copy(coverUrl = "https://example.com/other.jpg"),
                    ),
                )
            },
        )
        val viewModel = createViewModel(fixture.books, search)

        searchFor(viewModel, "데미안")

        assertEquals(3, viewModel.results().books.map { it.id }.distinct().size)
    }
}
