package com.project.inkling.domain

data class BookSearchResult(
    val title: String,
    // API에 저자가 없으면 빈 문자열이다.
    val author: String,
    val publisher: String? = null,
    val publishYear: Int? = null,
    val pageCount: Int? = null,
    val isbn13: String? = null,
    val description: String? = null,
    val coverUrl: String? = null,
)

sealed interface BookSearchOutcome {
    data class Found(val books: List<BookSearchResult>) : BookSearchOutcome

    data object Unavailable : BookSearchOutcome
}
