package com.project.inkling.data.repository

import com.project.inkling.domain.BookSearchCursor
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSearchPage
import com.project.inkling.domain.BookSearchResult

interface BookSearchRepository {
    // 제목이나 저자로 책을 찾는다.
    suspend fun search(query: String): BookSearchOutcome

    // 한 쪽씩 찾는다. [cursor]는 앞에서 받은 `next`이고, 처음에는 null이다.
    suspend fun searchPage(query: String, cursor: BookSearchCursor? = null): BookSearchPage {
        // 나눠 받지 않는 구현은 한 번에 끝난다.
        return when (val outcome = search(query)) {
            is BookSearchOutcome.Found -> BookSearchPage(outcome.books)
            BookSearchOutcome.Unavailable ->
                BookSearchPage(emptyList(), failure = BookSearchFailure.UNAVAILABLE)

            is BookSearchOutcome.Failed -> BookSearchPage(emptyList(), failure = outcome.failure)
        }
    }

    // 표지가 아닌 것으로 이미 확인한 도서관 주소를 뺀다. 요청을 보내지 않는다.
    fun withoutKnownPlaceholder(result: BookSearchResult): BookSearchResult = result

    // 도서관에 표지가 없는 책의 표지와 빈 책 소개를 채운다. 못 채우면 그대로 돌려준다.
    // [isSaving]이면 담는 중이라 목록의 대기 순서를 기다리지 않는다.
    suspend fun supplement(result: BookSearchResult, isSaving: Boolean = false): BookSearchResult =
        result
}
