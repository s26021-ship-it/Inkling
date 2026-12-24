package com.project.inkling.domain

import java.time.Instant
import java.time.LocalDate

data class Book(
    val id: String,
    val title: String,
    // API에 저자가 없으면 빈 문자열이다.
    val author: String,
    val publisher: String? = null,
    val publishYear: Int? = null,
    val pageCount: Int? = null,
    val isbn13: String? = null,
    val description: String? = null,
    val source: BookSource,
    val coverUrl: String? = null,
    val coverFile: String? = null,
    // 사용자가 색을 고른 적이 없으면 null이고, 색이 있으면 coverUrl과 coverFile은 null이다.
    val coverColor: CoverColor? = null,
    val status: ReadingStatus,
    // 0.5 단위를 1~10으로 담는다. 별점이 없으면 0이 아니라 null이다.
    val rating: Int? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val review: String? = null,
    val reviewedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    init {
        require(rating == null || rating in RATING_RANGE) { "별점은 1에서 10 사이여야 합니다." }
    }

    companion object {
        val RATING_RANGE = 1..10
    }
}

enum class BookSource { LIBRARY, MANUAL }

enum class ReadingStatus { WANT, READING, FINISHED, STOPPED }

enum class BookSort { RECENTLY_ADDED, RATING_HIGH, RATING_LOW, TITLE }

data class BookWithQuoteCount(
    val book: Book,
    val quoteCount: Int,
)

data class NewBook(
    // 저장을 연달아 눌러도 한 번만 저장되도록 미리 정한다.
    // 직접 등록은 화면에 들어올 때 하나, 검색 결과는 책마다 하나다.
    val id: String,
    val title: String,
    val author: String,
    val publisher: String? = null,
    val publishYear: Int? = null,
    val pageCount: Int? = null,
    val isbn13: String? = null,
    val description: String? = null,
    val source: BookSource,
    val coverUrl: String? = null,
    val coverColor: CoverColor? = null,
    val status: ReadingStatus = ReadingStatus.WANT,
)

data class BookInfo(
    val title: String,
    val author: String,
    val publisher: String?,
    val publishYear: Int?,
    val pageCount: Int?,
    // null이면 지금 표지(이미지나 색)를 그대로 둔다.
    val coverColor: CoverColor?,
)
