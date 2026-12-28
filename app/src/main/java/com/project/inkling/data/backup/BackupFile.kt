package com.project.inkling.data.backup

import com.project.inkling.data.db.BookEntity
import com.project.inkling.data.db.DailyPickEntity
import com.project.inkling.data.db.QuoteEntity
import kotlinx.serialization.Serializable

/**
 * 백업 파일의 모양. DB를 바꿔도 이미 만든 파일을 읽을 수 있도록 Entity와 따로 둔다.
 * 이름이나 뜻을 바꾸면 [BackupCodec.VERSION]을 올린다.
 */
@Serializable
data class BackupFile(
    // 기본값이 있으면 파일에 적히지 않으므로 두지 않는다.
    val format: String,
    val version: Int,
    val books: List<BackupBook>,
    // 저장한 순서대로 담는다.
    val quotes: List<BackupQuote>,
    val dailyPicks: List<BackupDailyPick>,
)

@Serializable
data class BackupBook(
    val id: String,
    val title: String,
    val author: String,
    val publisher: String? = null,
    val isbn13: String? = null,
    val description: String? = null,
    val publishYear: Int? = null,
    val pageCount: Int? = null,
    val source: String,
    val coverUrl: String? = null,
    val coverColor: String? = null,
    val status: String,
    val rating: Int? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val review: String? = null,
    val reviewedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupQuote(
    val id: String,
    val bookId: String,
    val text: String,
    val page: Int? = null,
    val thought: String? = null,
    val thoughtAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupDailyPick(
    val date: String,
    val quoteId: String,
)

internal fun BookEntity.toBackup() = BackupBook(
    id = id,
    title = title,
    author = author,
    publisher = publisher,
    isbn13 = isbn13,
    description = description,
    publishYear = publishYear,
    pageCount = pageCount,
    source = source,
    coverUrl = coverUrl,
    coverColor = coverColor,
    status = status,
    rating = rating,
    startDate = startDate,
    endDate = endDate,
    review = review,
    reviewedAt = reviewedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun BackupBook.toEntity() = BookEntity(
    id = id,
    title = title,
    author = author,
    publisher = publisher,
    isbn13 = isbn13,
    description = description,
    publishYear = publishYear,
    pageCount = pageCount,
    source = source,
    coverUrl = coverUrl,
    // 다른 기기의 파일 이름이라 백업에 담지 않는다.
    coverFile = null,
    coverColor = coverColor,
    status = status,
    rating = rating,
    startDate = startDate,
    endDate = endDate,
    review = review,
    reviewedAt = reviewedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun QuoteEntity.toBackup() = BackupQuote(
    id = id,
    bookId = bookId,
    text = text,
    page = page,
    thought = thought,
    thoughtAt = thoughtAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun BackupQuote.toEntity(savedOrder: Long) = QuoteEntity(
    id = id,
    bookId = bookId,
    text = text,
    page = page,
    thought = thought,
    thoughtAt = thoughtAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = null,
    savedOrder = savedOrder,
)

internal fun DailyPickEntity.toBackup() = BackupDailyPick(date, quoteId)

internal fun BackupDailyPick.toEntity() = DailyPickEntity(date, quoteId)
