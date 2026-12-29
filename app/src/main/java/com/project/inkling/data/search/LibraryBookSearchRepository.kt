package com.project.inkling.data.search

import com.project.inkling.data.cover.CoverSupplements
import com.project.inkling.data.cover.LibraryCoverCheck
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.domain.BookSearchCursor
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchField
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSearchPage
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.arrangeSearchResults
import com.project.inkling.domain.toIsbn13OrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** 도서관에서 책을 찾는다. ISBN이면 isbn만, 아니면 제목과 저자를 함께 조회해 합친다. */
internal class LibraryBookSearchRepository(
    private val librarySource: LibrarySource,
    private val searchCache: SearchCache,
    applicationScope: CoroutineScope,
    private val coverSupplements: CoverSupplements? = null,
    private val coverCheck: LibraryCoverCheck? = null,
) : BookSearchRepository {
    private val sharedRequests = SharedRequests<SearchKey, LibraryAnswer>(applicationScope)

    override suspend fun search(query: String): BookSearchOutcome {
        val page = searchPage(query)
        val failure = page.failure
        return when {
            page.books.isNotEmpty() || failure == null -> BookSearchOutcome.Found(page.books)
            failure == BookSearchFailure.UNAVAILABLE -> BookSearchOutcome.Unavailable
            else -> BookSearchOutcome.Failed(failure)
        }
    }

    override suspend fun searchPage(query: String, cursor: BookSearchCursor?): BookSearchPage {
        val searchText = query.trim().replace(WHITESPACES, " ")
        if (searchText.isEmpty()) return BookSearchPage(emptyList())
        val isbn = toIsbn13OrNull(searchText)
        val keys = (cursor ?: firstCursor(isIsbn = isbn != null)).nextPages
            .map { (field, page) -> SearchKey(field, isbn ?: searchText, page) }

        val answers = coroutineScope { keys.map { key -> async { find(key) } }.awaitAll() }

        val nextPages = mutableMapOf<BookSearchField, Int>()
        for ((key, answer) in keys.zip(answers)) {
            when (answer) {
                is LibraryAnswer.Found ->
                    if (!answer.page.isLast) nextPages[key.field] = key.page + 1

                // 실패한 쪽은 다시 받을 수 있게 남긴다.
                is LibraryAnswer.Failed -> nextPages[key.field] = key.page
            }
        }
        return BookSearchPage(
            books = arrangeSearchResults(
                results = answers.filterIsInstance<LibraryAnswer.Found>().flatMap { it.page.books },
                query = searchText,
            ),
            next = nextPages.takeIf { it.isNotEmpty() }?.let(::BookSearchCursor),
            failure = answers.filterIsInstance<LibraryAnswer.Failed>().minOfOrNull { it.failure },
        )
    }

    override suspend fun supplement(
        result: BookSearchResult,
        isSaving: Boolean,
    ): BookSearchResult {
        val libraryCover = result.coverUrl
        if (libraryCover != null && coverCheck?.isPlaceholder(libraryCover) != true) return result
        // 기본 이미지는 표지가 없는 것이다. 찾지 못해도 주소는 뺀다.
        val uncovered = result.copy(coverUrl = null)
        val supplement = coverSupplements?.find(uncovered, isUrgent = isSaving) ?: return uncovered
        return uncovered.copy(
            coverUrl = supplement.thumbnailUrl,
            description = result.description?.takeUnless(String::isBlank)
                ?: supplement.contents
                ?: result.description,
        )
    }

    override fun withoutKnownPlaceholder(result: BookSearchResult): BookSearchResult {
        val coverUrl = result.coverUrl ?: return result
        if (coverCheck?.isKnownPlaceholder(coverUrl) != true) return result
        return result.copy(coverUrl = null)
    }

    private suspend fun find(key: SearchKey): LibraryAnswer {
        val stoppedAnswer = LibraryAnswer.Failed(BookSearchFailure.OTHER)
        return sharedRequests.await(key, onStopped = stoppedAnswer) {
            val ticket = searchCache.ticket()
            val cachedPage = searchCache.read(key)
            if (cachedPage != null) {
                LibraryAnswer.Found(cachedPage)
            } else {
                librarySource.find(key.field, key.query, key.page).also { answer ->
                    if (answer is LibraryAnswer.Found) searchCache.write(key, answer.page, ticket)
                }
            }
        }
    }

    private fun firstCursor(isIsbn: Boolean): BookSearchCursor {
        val fields = if (isIsbn) {
            listOf(BookSearchField.ISBN)
        } else {
            listOf(BookSearchField.TITLE, BookSearchField.AUTHOR)
        }
        return BookSearchCursor(fields.associateWith { 1 })
    }

    private companion object {
        val WHITESPACES = Regex("""\s+""")
    }
}
