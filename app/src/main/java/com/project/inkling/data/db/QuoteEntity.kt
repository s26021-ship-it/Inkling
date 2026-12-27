package com.project.inkling.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.project.inkling.domain.Quote
import com.project.inkling.domain.QuoteWithBook
import java.time.Instant

@Entity(
    tableName = "Quote",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookId", "createdAt"), Index("createdAt")],
)
data class QuoteEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val text: String,
    val page: Int?,
    val thought: String?,
    val thoughtAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    // 값이 있으면 삭제 대기 중이다. 삭제를 가리키는 번호로도 쓴다.
    val deletedAt: Long?,
    // 한 번에 저장한 문장은 시각이 같아 고른 순서를 따로 남긴다.
    val savedOrder: Long,
)

data class QuoteWithBookRow(
    @Embedded val quote: QuoteEntity,
    @Relation(parentColumn = "bookId", entityColumn = "id")
    val book: BookEntity,
)

data class BookQuoteCountRow(
    val bookId: String,
    val title: String,
    val quoteCount: Int,
)

internal fun QuoteEntity.toQuote(): Quote {
    return Quote(
        id = id,
        bookId = bookId,
        text = text,
        page = page,
        thought = thought,
        thoughtAt = thoughtAt?.let(Instant::ofEpochMilli),
        createdAt = Instant.ofEpochMilli(createdAt),
        updatedAt = Instant.ofEpochMilli(updatedAt),
    )
}

internal fun Quote.toEntity(savedOrder: Long): QuoteEntity {
    return QuoteEntity(
        id = id,
        bookId = bookId,
        text = text,
        page = page,
        thought = thought,
        thoughtAt = thoughtAt?.toEpochMilli(),
        createdAt = createdAt.toEpochMilli(),
        updatedAt = updatedAt.toEpochMilli(),
        deletedAt = null,
        savedOrder = savedOrder,
    )
}

internal fun QuoteWithBookRow.toQuoteWithBook(): QuoteWithBook {
    return QuoteWithBook(quote.toQuote(), book.toBook())
}
