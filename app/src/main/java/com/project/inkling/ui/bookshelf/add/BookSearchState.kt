package com.project.inkling.ui.bookshelf.add

import androidx.compose.runtime.Immutable
import com.project.inkling.domain.BookSearchResult

/** 검색 결과 영역의 상태. [query]는 그 결과를 받은 검색어다. */
@Immutable
sealed interface BookSearchState {
    /** 검색어가 짧거나 아직 답이 없다. */
    data object Idle : BookSearchState

    data class Results(val query: String, val books: List<FoundBook>) : BookSearchState

    data class NoResults(val query: String) : BookSearchState

    data class Unavailable(val query: String) : BookSearchState
}

/** 검색 결과 한 권. [shelfBookId]는 책장에 있는 같은 판의 책이다. */
@Immutable
data class FoundBook(
    val id: String,
    val result: BookSearchResult,
    val shelfBookId: String? = null,
)
