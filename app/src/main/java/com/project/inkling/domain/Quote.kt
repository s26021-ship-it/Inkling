package com.project.inkling.domain

import java.time.Instant

data class Quote(
    val id: String,
    val bookId: String,
    val text: String,
    val page: Int? = null,
    val thought: String? = null,
    // 생각 글이 실제로 바뀐 시각이다. 생각이 없으면 null이다.
    val thoughtAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
)

data class NewQuote(
    // 화면에 들어올 때 정해 두면 저장을 연달아 눌러도 한 번만 저장된다.
    val id: String,
    val text: String,
    val page: Int? = null,
    val thought: String? = null,
)

data class QuoteWithBook(
    val quote: Quote,
    val book: Book,
)

// 모은 문장 전체의 정렬이다.
enum class QuoteSort { LATEST, BOOK }

// 책 한 권 안에서의 정렬이다.
enum class BookQuoteSort { PAGE, LATEST }
