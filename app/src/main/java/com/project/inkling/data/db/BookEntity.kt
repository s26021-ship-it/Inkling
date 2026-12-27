package com.project.inkling.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.BookWithQuoteCount
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import java.time.Instant
import java.time.LocalDate

@Entity(
    tableName = "Book",
    indices = [Index("isbn13"), Index("status")],
)
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val publisher: String?,
    val isbn13: String?,
    val description: String?,
    val publishYear: Int?,
    val pageCount: Int?,
    val source: String,
    val coverUrl: String?,
    val coverFile: String?,
    // `#RRGGBB`
    val coverColor: String?,
    val status: String,
    val rating: Int?,
    // 날짜는 시간대 없는 `YYYY-MM-DD`, 시각은 UTC 밀리초다.
    val startDate: String?,
    val endDate: String?,
    val review: String?,
    val reviewedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
)

data class BookWithCountRow(
    @Embedded val book: BookEntity,
    val quoteCount: Int,
)

internal fun BookEntity.toBook(): Book {
    return Book(
        id = id,
        title = title,
        author = author,
        publisher = publisher,
        publishYear = publishYear,
        pageCount = pageCount,
        isbn13 = isbn13,
        description = description,
        source = BookSource.valueOf(source),
        coverUrl = coverUrl,
        coverFile = coverFile,
        coverColor = coverColor?.let(CoverColor::fromHexOrNull),
        status = ReadingStatus.valueOf(status),
        rating = rating,
        startDate = startDate?.let(LocalDate::parse),
        endDate = endDate?.let(LocalDate::parse),
        review = review,
        reviewedAt = reviewedAt?.let(Instant::ofEpochMilli),
        createdAt = Instant.ofEpochMilli(createdAt),
        updatedAt = Instant.ofEpochMilli(updatedAt),
    )
}

internal fun Book.toEntity(): BookEntity {
    return BookEntity(
        id = id,
        title = title,
        author = author,
        publisher = publisher,
        isbn13 = isbn13,
        description = description,
        publishYear = publishYear,
        pageCount = pageCount,
        source = source.name,
        coverUrl = coverUrl,
        coverFile = coverFile,
        coverColor = coverColor?.toHex(),
        status = status.name,
        rating = rating,
        startDate = startDate?.toString(),
        endDate = endDate?.toString(),
        review = review,
        reviewedAt = reviewedAt?.toEpochMilli(),
        createdAt = createdAt.toEpochMilli(),
        updatedAt = updatedAt.toEpochMilli(),
    )
}

internal fun BookWithCountRow.toBookWithQuoteCount(): BookWithQuoteCount {
    return BookWithQuoteCount(book.toBook(), quoteCount)
}
