package com.project.inkling.ui.bookshelf.add

import androidx.compose.runtime.Immutable
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchResult

/** 검색 결과 영역의 상태. [query]는 그 결과를 받은 검색어다. */
@Immutable
sealed interface BookSearchState {
    /** 검색어가 짧거나 아직 답이 없다. */
    data object Idle : BookSearchState

    /** 첫 답을 기다린다. 앞의 결과가 보이는 동안에는 그 목록을 그대로 둔다. */
    data class Searching(val query: String) : BookSearchState

    /**
     * @param isComplete 끝까지 받아 [books]의 수가 정확한 건수인지.
     * @param failure 일부나 다음 쪽을 받지 못한 이유.
     * @param supplementRound 새 답마다 달라진다. 보이는 줄이 표지 보완을 다시 요청하는 기준이다.
     */
    data class Results(
        val query: String,
        val books: List<FoundBook>,
        val isComplete: Boolean = true,
        val failure: BookSearchFailure? = null,
        val supplementRound: Int = 0,
    ) : BookSearchState

    data class NoResults(val query: String) : BookSearchState

    data class Unavailable(val query: String) : BookSearchState

    /** 다시 시도할 수 있는 실패. */
    data class Failed(val query: String, val failure: BookSearchFailure) : BookSearchState
}

/** 검색 결과 한 권. [shelfBookId]는 책장에 있는 같은 판의 책이다. */
@Immutable
data class FoundBook(
    val id: String,
    val result: BookSearchResult,
    val shelfBookId: String? = null,
)
