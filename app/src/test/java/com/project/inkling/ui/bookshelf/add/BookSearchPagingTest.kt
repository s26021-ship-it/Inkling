package com.project.inkling.ui.bookshelf.add

import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.domain.BookSearchCursor
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchField
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSearchPage
import com.project.inkling.domain.BookSearchResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 여러 쪽으로 나뉜 결과를 이어 붙이고 실패한 쪽을 다시 받는지 확인한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class BookSearchPagingTest {
    private val requests = mutableListOf<Pair<String, Int>>()
    private var pageDelayMillis = 0L
    private var pageOf: (query: String, page: Int) -> BookSearchPage = { _, _ -> pageWith() }

    private val search = object : BookSearchRepository {
        override suspend fun search(query: String): BookSearchOutcome = error("쪽 단위로만 부른다")

        override suspend fun searchPage(query: String, cursor: BookSearchCursor?): BookSearchPage {
            val page = cursor?.nextPages?.values?.single() ?: 1
            requests += query to page
            delay(pageDelayMillis)
            return pageOf(query, page)
        }
    }

    private fun cursor(page: Int) = BookSearchCursor(mapOf(BookSearchField.TITLE to page))

    private fun pageWith(
        vararg titles: String,
        next: Int? = null,
        failure: BookSearchFailure? = null,
    ) = BookSearchPage(titles.map { BookSearchResult(it, "저자") }, next?.let(::cursor), failure)

    private fun TestScope.createViewModel(
        books: BookRepository,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = BookAddViewModel(false, handle, books, search).cancelledAfterTest().also { settle() }

    private fun TestScope.searchFor(viewModel: BookAddViewModel, query: String) {
        type(viewModel.uiState.value.query, query)
        advanceTimeBy(400)
        settle()
    }

    private val BookAddViewModel.search get() = uiState.value.search
    private val BookAddViewModel.results get() = search as BookSearchState.Results
    private val BookAddViewModel.titles get() = results.books.map { it.result.title }

    @Test
    fun nextPage_isAppended_withoutMovingShownRowsOrRepeatingBooks() = runViewModelTest { fixture ->
        pageOf = { _, page ->
            if (page == 1) pageWith("나", "가", next = 2) else pageWith("가", "데미안", "나", "다")
        }
        val handle = SavedStateHandle()
        val viewModel = createViewModel(fixture.books, handle)
        searchFor(viewModel, "데미안")
        val firstIds = viewModel.results.books.map { it.id }
        assertFalse(viewModel.results.isComplete)

        viewModel.loadMoreResults()
        settle()

        assertEquals(listOf("나", "가", "데미안", "다"), viewModel.titles)
        assertTrue(viewModel.results.isComplete)
        val ids = viewModel.results.books.map { it.id }
        assertEquals(firstIds, ids.take(2))
        assertEquals(4, ids.distinct().size)

        viewModel.loadMoreResults()
        settle()
        assertEquals(2, requests.size)

        val restored = createViewModel(fixture.books, handle)
        advanceTimeBy(400)
        settle()
        restored.loadMoreResults()
        settle()
        assertEquals(ids, restored.results.books.map { it.id })
    }

    @Test
    fun booksThatDifferOnlyInUnlistedFields_haveDistinctIdsAcrossPages() = runViewModelTest { fixture ->
        pageOf = { _, page ->
            BookSearchPage(
                books = listOf(BookSearchResult("데미안", "저자", isbn13 = "978000000000$page")),
                next = if (page < 3) cursor(page + 1) else null,
            )
        }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")
        repeat(2) {
            viewModel.loadMoreResults()
            settle()
        }

        assertEquals(3, viewModel.results.books.map { it.id }.distinct().size)
    }

    @Test
    fun repeatedSignals_requestOnePage() = runViewModelTest { fixture ->
        pageOf = { _, page -> pageWith("책 $page", next = page + 1) }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")
        pageDelayMillis = 100

        repeat(3) { viewModel.loadMoreResults() }
        advanceTimeBy(101)
        settle()

        assertEquals(listOf("책 1", "책 2"), viewModel.titles)
        assertEquals(listOf(1, 2), requests.map { it.second })
    }

    @Test
    fun pagesWithOnlyKnownBooks_areSkipped_upToALimit() = runViewModelTest { fixture ->
        pageOf = { _, page ->
            if (page == 4) pageWith("새 책", next = 5) else pageWith("데미안", next = page + 1)
        }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")

        viewModel.loadMoreResults()
        settle()
        assertEquals(listOf("데미안", "새 책"), viewModel.titles)

        viewModel.loadMoreResults()
        settle()
        assertEquals(9, requests.last().second)
        assertEquals(2, viewModel.titles.size)
    }

    @Test
    fun failedNextPage_keepsTheList_andLoadsAgainOnlyOnRetry() = runViewModelTest { fixture ->
        var isFailing = true
        pageOf = { _, page ->
            when {
                page == 1 -> pageWith("데미안", next = 2)
                isFailing -> pageWith(next = 2, failure = BookSearchFailure.OFFLINE)
                else -> pageWith("새 책")
            }
        }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")
        viewModel.loadMoreResults()
        settle()
        assertEquals(listOf("데미안"), viewModel.titles)
        assertEquals(BookSearchFailure.OFFLINE, viewModel.results.failure)
        assertFalse(viewModel.results.isComplete)

        viewModel.loadMoreResults()
        settle()
        assertEquals(2, requests.size)

        isFailing = false
        viewModel.retrySearch()
        settle()
        assertEquals(listOf("데미안", "새 책"), viewModel.titles)
        assertNull(viewModel.results.failure)
        assertTrue(viewModel.results.isComplete)
    }

    @Test
    fun partialFailure_isShownWithTheBooks_andSubmittingAgainDoesNothing() = runViewModelTest { fixture ->
        pageOf = { _, _ -> pageWith("데미안", next = 1, failure = BookSearchFailure.OTHER) }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")
        assertEquals(BookSearchFailure.OTHER, viewModel.results.failure)

        viewModel.submitSearch()
        settle()
        assertEquals(1, requests.size)
    }

    @Test
    fun failureWithoutBooks_canBeRetried_andShowsSearchingMeanwhile() = runViewModelTest { fixture ->
        pageOf = { _, _ -> pageWith(next = 1, failure = BookSearchFailure.OFFLINE) }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")
        assertEquals(
            BookSearchState.Failed("데미안", BookSearchFailure.OFFLINE),
            viewModel.search,
        )

        pageOf = { _, _ -> pageWith() }
        pageDelayMillis = 100
        viewModel.retrySearch()
        settle()
        assertEquals(BookSearchState.Searching("데미안"), viewModel.search)

        advanceTimeBy(101)
        settle()
        assertEquals(BookSearchState.NoResults("데미안"), viewModel.search)
    }

    @Test
    fun searching_isShownOnlyWhenThereIsNoList() = runViewModelTest { fixture ->
        pageDelayMillis = 100
        pageOf = { query, _ -> pageWith(query) }
        val viewModel = createViewModel(fixture.books)
        type(viewModel.uiState.value.query, "데미안")
        assertEquals(BookSearchState.Idle, viewModel.search)

        searchFor(viewModel, "데미안")
        assertEquals(BookSearchState.Searching("데미안"), viewModel.search)
        advanceTimeBy(101)
        settle()

        searchFor(viewModel, "페스트")
        assertEquals(listOf("데미안"), viewModel.titles)
        advanceTimeBy(101)
        settle()
        assertEquals(listOf("페스트"), viewModel.titles)
    }

    @Test
    fun scrollingTheOldList_whileTypingANewQuery_requestsNothing() = runViewModelTest { fixture ->
        pageOf = { query, page -> pageWith("$query $page", next = page + 1) }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")

        type(viewModel.uiState.value.query, "페스트")
        viewModel.loadMoreResults()
        settle()
        assertEquals(1, requests.size)

        advanceTimeBy(400)
        settle()
        assertEquals(listOf("페스트 1"), viewModel.titles)
    }

    @Test
    fun lateNextPageOfTheOldQuery_isDropped() = runViewModelTest { fixture ->
        pageOf = { query, page -> pageWith("$query $page", next = page + 1) }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")
        pageDelayMillis = 1_000
        viewModel.loadMoreResults()
        settle()

        searchFor(viewModel, "페스트")
        advanceTimeBy(2_000)
        settle()

        assertEquals(listOf("페스트 1"), viewModel.titles)
    }

    @Test
    fun shelfBook_isMarkedOnTheAppendedRow() = runViewModelTest { fixture ->
        pageOf = { _, page ->
            if (page == 1) pageWith("데미안", next = 2) else pageWith("페스트")
        }
        val viewModel = createViewModel(fixture.books)
        searchFor(viewModel, "데미안")
        viewModel.loadMoreResults()
        settle()

        viewModel.onBookAction(viewModel.results.books[1].id)
        settle()

        assertEquals(
            listOf(null, viewModel.results.books[1].id),
            viewModel.results.books.map { it.shelfBookId },
        )
    }
}
