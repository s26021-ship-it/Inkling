package com.project.inkling.data.repository

import com.project.inkling.domain.Book
import com.project.inkling.domain.BookInfo
import com.project.inkling.domain.NewBook
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import java.time.Instant
import java.time.LocalDate

// 메모리와 DB 저장소가 같은 규칙으로 책을 고치도록 함께 쓴다.

internal fun NewBook.toBook(addedAt: Instant): Book {
    return Book(
        id = id,
        title = title,
        author = author,
        publisher = publisher.blankToNull(),
        publishYear = publishYear,
        pageCount = pageCount,
        isbn13 = isbn13.blankToNull(),
        description = description.blankToNull(),
        source = source,
        coverUrl = coverUrl.blankToNull().takeIf { coverColor == null },
        coverColor = coverColor,
        status = status,
        createdAt = addedAt,
        updatedAt = addedAt,
    )
}

internal fun Book.withInfo(bookInfo: BookInfo, updatedAt: Instant): Book {
    return copy(
        title = bookInfo.title,
        author = bookInfo.author,
        publisher = bookInfo.publisher.blankToNull(),
        publishYear = bookInfo.publishYear,
        pageCount = bookInfo.pageCount,
        // 색을 고르면 표지 이미지를 버린 것이다.
        coverUrl = coverUrl.takeIf { bookInfo.coverColor == null },
        coverFile = coverFile.takeIf { bookInfo.coverColor == null },
        coverColor = bookInfo.coverColor ?: coverColor,
        updatedAt = updatedAt,
    )
}

internal fun Book.withReadingRecord(record: ReadingRecord, updatedAt: Instant): Book {
    return copy(
        status = record.status,
        startDate = record.startDate,
        endDate = record.endDate,
        updatedAt = updatedAt,
    )
}

internal fun Book.withReview(
    status: ReadingStatus,
    rating: Int?,
    startDate: LocalDate?,
    endDate: LocalDate?,
    review: String?,
    savedAt: Instant,
): Book {
    val newReview = review.blankToNull()
    return copy(
        status = status,
        rating = rating,
        startDate = startDate,
        endDate = endDate,
        review = newReview,
        reviewedAt = when (newReview) {
            null -> null
            this.review -> reviewedAt
            else -> savedAt
        },
        updatedAt = savedAt,
    )
}
