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

    data class Failed(val failure: BookSearchFailure) : BookSearchOutcome
}

/** 두 조회가 다르게 실패하면 앞에 적은 것을 알린다. */
enum class BookSearchFailure {
    /** 키가 없거나 잘못돼 다시 시도해도 소용없다. */
    UNAVAILABLE,

    /** 인터넷에 연결되어 있지 않다. */
    OFFLINE,

    OTHER,
}

/** 도서관에 따로 묻는 칸. 통합 검색어가 없어 칸마다 쪽 번호와 끝이 다르다. */
enum class BookSearchField { TITLE, AUTHOR, ISBN }

/** 이어서 받을 쪽. 끝까지 받은 칸은 들어 있지 않다. */
data class BookSearchCursor(val nextPages: Map<BookSearchField, Int>)

/**
 * 한 번에 받은 결과. [books]와 [failure]가 함께 있으면 한쪽 조회만 실패한 것이다.
 *
 * @param next 끝까지 받았으면 null이다. 실패한 쪽은 여기에 남아 다시 받을 수 있다.
 */
data class BookSearchPage(
    val books: List<BookSearchResult>,
    val next: BookSearchCursor? = null,
    val failure: BookSearchFailure? = null,
)
