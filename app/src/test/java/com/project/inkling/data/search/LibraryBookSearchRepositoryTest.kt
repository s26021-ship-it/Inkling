package com.project.inkling.data.search

import com.project.inkling.data.cover.CoverSupplement
import com.project.inkling.data.cover.CoverSupplements
import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.domain.BookSearchCursor
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchField
import com.project.inkling.domain.BookSearchField.AUTHOR
import com.project.inkling.domain.BookSearchField.ISBN
import com.project.inkling.domain.BookSearchField.TITLE
import com.project.inkling.domain.BookSearchOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryBookSearchRepositoryTest {
    private val requests = mutableListOf<Triple<BookSearchField, String, Int>>()
    private var cancelledCount = 0
    private var answerOf: suspend (BookSearchField, Int) -> LibraryAnswer = { _, _ -> found() }
    private val dao = FakeSearchPageDao()
    private val cache = SearchCache(dao, FakeCurrentTime(), { true }, {})

    private fun TestScope.createRepository(scope: CoroutineScope = backgroundScope) =
        LibraryBookSearchRepository(
            librarySource = { field, query, page ->
                requests += Triple(field, query, page)
                answerOf(field, page)
            },
            searchCache = cache,
            applicationScope = scope,
        )

    private fun found(vararg titles: String, isLast: Boolean = true) =
        LibraryAnswer.Found(LibraryPage(titles.map { result(it) }, isLast))

    private fun failed(failure: BookSearchFailure = BookSearchFailure.OTHER) =
        LibraryAnswer.Failed(failure)

    @Test
    fun isbn_isSearchedAlone_andOtherTextByTitleAndAuthor() = runTest {
        val repository = createRepository()

        repository.searchPage("89-374-6044-0")
        assertEquals(listOf(Triple(ISBN, "9788937460449", 1)), requests)

        requests.clear()
        repository.searchPage("  어린   왕자 ")
        assertEquals(
            listOf(Triple(TITLE, "어린 왕자", 1), Triple(AUTHOR, "어린 왕자", 1)),
            requests,
        )
        assertEquals(BookSearchOutcome.Found(emptyList()), repository.search(" "))
    }

    @Test
    fun titleAndAuthor_haveTheirOwnPagesAndEnds() = runTest {
        answerOf = { field, page ->
            if (field == TITLE) {
                found("제목 $page", isLast = page == 3)
            } else {
                found("저자 $page", isLast = true)
            }
        }
        val repository = createRepository()

        val first = repository.searchPage("제목")
        assertEquals(listOf("제목 1", "저자 1"), first.books.map { it.title })
        assertEquals(BookSearchCursor(mapOf(TITLE to 2)), first.next)

        val second = repository.searchPage("제목", first.next)
        assertEquals(listOf("제목 2"), second.books.map { it.title })
        val third = repository.searchPage("제목", second.next)
        assertNull(third.next)
        assertEquals(4, requests.size)
    }

    @Test
    fun oneFailure_showsTheOther_andOnlyTheFailedPageStaysForRetry() = runTest {
        answerOf = { field, _ -> if (field == AUTHOR) failed() else found("데미안") }
        val repository = createRepository()

        val page = repository.searchPage("데미안")
        assertEquals(listOf("데미안"), page.books.map { it.title })
        assertEquals(BookSearchFailure.OTHER, page.failure)
        assertEquals(BookSearchCursor(mapOf(AUTHOR to 1)), page.next)
        assertTrue(repository.search("데미안") is BookSearchOutcome.Found)
    }

    @Test
    fun oneFailureAndNoBooks_isAFailure() = runTest {
        answerOf = { field, _ -> if (field == AUTHOR) failed(BookSearchFailure.OFFLINE) else found() }
        assertEquals(
            BookSearchOutcome.Failed(BookSearchFailure.OFFLINE),
            createRepository().search("데미안"),
        )

        answerOf = { field, _ ->
            failed(if (field == AUTHOR) BookSearchFailure.UNAVAILABLE else BookSearchFailure.OTHER)
        }
        assertEquals(BookSearchOutcome.Unavailable, createRepository().search("페스트"))
    }

    @Test
    fun answers_areCached_butFailuresAreNot() = runTest {
        answerOf = { field, _ -> if (field == AUTHOR) failed() else found("데미안") }
        val repository = createRepository()

        repository.searchPage("데미안")
        repository.searchPage("데미안")

        assertEquals(listOf(TITLE, AUTHOR, AUTHOR), requests.map { it.first })
        assertEquals(listOf("TITLE"), dao.rows.map { it.field })
    }

    @Test
    fun brokenCache_doesNotStopTheSearch() = runTest {
        dao.isFailing = true
        answerOf = { _, _ -> found("데미안") }

        assertEquals(1, createRepository().searchPage("데미안").books.size)
    }

    @Test
    fun sameRequest_isShared_andSurvivesWhenOneScreenLeaves() = runTest {
        answerOf = { _, _ ->
            delay(100)
            found("데미안")
        }
        val repository = createRepository()

        val leaving = launch { repository.searchPage("데미안") }
        val staying = async { repository.searchPage("데미안") }
        runCurrent()
        leaving.cancel()

        assertEquals(1, staying.await().books.size)
        assertEquals(2, requests.size)
    }

    @Test
    fun request_isCancelledWhenEveryScreenLeaves_andStartsAgainLater() = runTest {
        answerOf = { _, _ ->
            try {
                awaitCancellation()
            } finally {
                cancelledCount++
            }
        }
        val repository = createRepository()
        val screens = List(2) { launch { repository.searchPage("데미안") } }
        runCurrent()

        screens.forEach { it.cancel() }
        runCurrent()
        assertEquals(2, cancelledCount)

        answerOf = { _, _ -> found("데미안") }
        assertEquals(1, repository.searchPage("데미안").books.size)
    }

    @Test
    fun stoppedRequest_isAFailureForALivingScreen() = runTest {
        answerOf = { _, _ -> awaitCancellation() }
        val requestScope = CoroutineScope(StandardTestDispatcher(testScheduler) + Job())
        val repository = createRepository(requestScope)
        val answer = async { repository.search("데미안") }
        runCurrent()

        requestScope.cancel()

        assertEquals(BookSearchOutcome.Failed(BookSearchFailure.OTHER), answer.await())
    }

    @Test
    fun cacheClearedDuringARequest_doesNotGetTheQueryBack() = runTest {
        answerOf = { _, _ ->
            delay(100)
            found("데미안")
        }
        val repository = createRepository()
        val answer = async { repository.searchPage("데미안") }
        runCurrent()

        cache.clear()

        assertEquals(1, answer.await().books.size)
        assertEquals(emptyList<SearchPageEntity>(), dao.rows)
    }

    @Test
    fun supplement_fillsOnlyMissingCoverAndBlankDescription() = runTest {
        val proxied = mutableListOf<String>()
        val repository = LibraryBookSearchRepository(
            librarySource = { _, _, _ -> found() },
            searchCache = cache,
            applicationScope = backgroundScope,
            coverSupplements = CoverSupplements(
                coverProxy = { book ->
                    proxied += book.title
                    CoverSupplement("https://search1.kakaocdn.net/a", "카카오 소개")
                },
                applicationScope = backgroundScope,
                currentTime = FakeCurrentTime(),
            ),
        )
        val library = result("데미안").copy(pageCount = 240, description = " ")

        assertEquals(
            library.copy(coverUrl = "https://search1.kakaocdn.net/a", description = "카카오 소개"),
            repository.supplement(library),
        )
        assertEquals(
            "도서관 소개",
            repository.supplement(library.copy(description = "도서관 소개")).description,
        )
        val covered = result("페스트").copy(coverUrl = "https://nl.go.kr/a.jpg")
        assertEquals(covered, repository.supplement(covered))
        assertEquals(listOf("데미안"), proxied)
    }
}
