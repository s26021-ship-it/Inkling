package com.project.inkling.ui.bookshelf.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.domain.BookSearchOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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

    @Test
    fun shownRowWithoutCover_isFilledOnce_andKeepsItsId() = runViewModelTest { fixture ->
        val search = FakeSearchRepository(
            outcome = { BookSearchOutcome.Found(listOf(demian, plague)) },
        )
        search.supplementOf = { if (it.coverUrl == null) it.withCover() else it }
        val viewModel = createViewModel(fixture.books, search)
        searchFor(viewModel, "데미안")
        val ids = viewModel.results().books.map { it.id }

        ids.forEach(viewModel::onResultShown)
        settle()
        ids.forEach(viewModel::onResultShown)
        settle()

        // 도서관 표지가 기본 이미지일 수 있어 보인 줄은 한 번씩 묻는다.
        assertEquals(listOf("데미안", "페스트"), search.supplementRequests)
        assertEquals(ids, viewModel.results().books.map { it.id })
        assertEquals(demian.withCover(), viewModel.results().books.first().result)
    }

    @Test
    fun newQuery_cancelsRunningSupplements_andItsRowsAskAgain() = runViewModelTest { fixture ->
        val search = FakeSearchRepository()
        search.supplementDelayMillis = 5_000
        search.supplementOf = { it.withCover() }
        val viewModel = createViewModel(fixture.books, search)
        searchFor(viewModel, "데미")
        val round = viewModel.results().supplementRound
        val id = viewModel.results().books.single().id
        viewModel.onResultShown(id)
        settle()

        searchFor(viewModel, "데미안")

        assertEquals(listOf("데미안"), search.cancelledSupplements)
        assertNotEquals(round, viewModel.results().supplementRound)
        viewModel.onResultShown(id)
        advanceTimeBy(5_000)
        settle()
        assertEquals(2, search.supplementRequests.size)
        assertEquals(demian.withCover(), viewModel.results().books.single().result)
    }

    @Test
    fun add_waitsForTheCover_andSavesOnceWhenPressedTwice() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val search = FakeSearchRepository()
        search.supplementDelayMillis = 1_000
        search.supplementOf = { it.withCover() }
        val viewModel = createViewModel(books, search)
        searchFor(viewModel, "데미안")
        val found = viewModel.results().books.single()

        viewModel.onBookAction(found.id)
        viewModel.onBookAction(found.id)
        settle()
        assertEquals(0, books.addedBooks.size)
        advanceTimeBy(1_100)
        settle()

        assertEquals(demian.withCover().coverUrl, books.addedBooks.single().coverUrl)
        assertEquals("카카오 소개", books.addedBooks.single().description)
    }

    @Test
    fun slowCover_isGivenUpAfterTwoSeconds() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val search = FakeSearchRepository()
        search.supplementDelayMillis = 10_000
        search.supplementOf = { it.withCover() }
        val viewModel = createViewModel(books, search)
        searchFor(viewModel, "데미안")

        viewModel.onBookAction(viewModel.results().books.single().id)
        advanceTimeBy(1_999)
        settle()
        assertEquals(0, books.addedBooks.size)
        advanceTimeBy(1)
        settle()

        assertNull(books.addedBooks.single().coverUrl)
        // 저장은 취소되지 않으므로 테스트 안에서 끝낸다.
        advanceTimeBy(100)
        settle()
    }

    @Test
    fun leavingWhileWaiting_stillSavesTheBook() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val search = FakeSearchRepository()
        search.supplementDelayMillis = 1_000
        val viewModel = createViewModel(books, search)
        searchFor(viewModel, "데미안")
        viewModel.onBookAction(viewModel.results().books.single().id)
        settle()

        viewModel.viewModelScope.cancel()
        advanceTimeBy(1_100)
        settle()

        assertEquals(1, fixture.books.observeBookCount().first())
    }
    @Test
    fun sameAnswerAgain_stillStartsANewSupplementRound() = runViewModelTest { fixture ->
        val viewModel = createViewModel(fixture.books, FakeSearchRepository())
        searchFor(viewModel, "데미안")
        val round = viewModel.results().supplementRound

        type(viewModel.uiState.value.query, "데미안 2")
        searchFor(viewModel, "데미안")

        assertNotEquals(round, viewModel.results().supplementRound)
    }

    @Test
    fun oneBookWaitingForItsCover_doesNotBlockAddingAnother() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val search = FakeSearchRepository(
            outcome = { BookSearchOutcome.Found(listOf(demian, plague)) },
        )
        search.supplementDelayMillis = 1_000
        val viewModel = createViewModel(books, search)
        searchFor(viewModel, "데미안")
        val (slow, ready) = viewModel.results().books
        search.supplementDelayMillis = 1_000

        viewModel.onBookAction(slow.id)
        settle()
        search.supplementDelayMillis = 0
        viewModel.onBookAction(ready.id)
        viewModel.onBookAction(slow.id)
        settle()

        assertEquals(listOf("페스트"), books.addedBooks.map { it.title })
        advanceTimeBy(1_200)
        settle()
        assertEquals(listOf("페스트", "데미안"), books.addedBooks.map { it.title })
    }

    @Test
    fun selectingMode_takesOnlyTheFirstChoiceWhileSaving() = runViewModelTest { fixture ->
        val books = CountingBookRepository(fixture.books)
        val search = FakeSearchRepository(
            outcome = { BookSearchOutcome.Found(listOf(demian, plague)) },
        )
        search.supplementDelayMillis = 1_000
        val viewModel = createViewModel(books, search, isSelecting = true)
        searchFor(viewModel, "데미안")
        val (first, second) = viewModel.results().books

        viewModel.onBookAction(first.id)
        settle()
        viewModel.onBookAction(second.id)
        advanceTimeBy(1_200)
        settle()

        assertEquals(listOf("데미안"), books.addedBooks.map { it.title })
        assertEquals(first.id, viewModel.uiState.value.selectedBookId)
    }
}
