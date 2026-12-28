package com.project.inkling.data.repository

import com.project.inkling.domain.BookSearchCursor
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSearchPage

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
}
