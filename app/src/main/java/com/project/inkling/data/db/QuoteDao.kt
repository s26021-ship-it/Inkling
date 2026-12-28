package com.project.inkling.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface QuoteDao {
    @Transaction
    @RawQuery(observedEntities = [QuoteEntity::class, BookEntity::class])
    fun observeWithBooks(query: SupportSQLiteQuery): Flow<List<QuoteWithBookRow>>

    @RawQuery(observedEntities = [QuoteEntity::class])
    fun observeQuotes(query: SupportSQLiteQuery): Flow<List<QuoteEntity>>

    @Query("SELECT COUNT(*) FROM Quote WHERE deletedAt IS NULL")
    fun observeCount(): Flow<Int>

    @Transaction
    @RawQuery
    suspend fun findWithBooks(query: SupportSQLiteQuery): List<QuoteWithBookRow>

    // 묶음의 개수나 가장 최근 시각처럼 숫자 하나를 읽는다. 맞는 문장이 없으면 null이다.
    @RawQuery
    suspend fun findNumber(query: SupportSQLiteQuery): Long?

    @RawQuery
    suspend fun findBookCounts(query: SupportSQLiteQuery): List<BookQuoteCountRow>

    @Query("SELECT COUNT(*) FROM Quote WHERE deletedAt IS NULL")
    suspend fun count(): Int

    @Query("SELECT * FROM Quote WHERE id = :quoteId AND deletedAt IS NULL")
    suspend fun findVisible(quoteId: String): QuoteEntity?

    @Query("SELECT * FROM Quote WHERE deletedAt IS NULL ORDER BY savedOrder, id")
    suspend fun findAllVisible(): List<QuoteEntity>

    // 지금 문장이 삭제 대기 중이어도 그 자리의 다음이고, 끝이거나 지금 문장이 없으면 맨 앞이다.
    // 순서는 domain의 nextQuoteAfter와 같다.
    @Transaction
    @Query(
        """
        SELECT * FROM Quote WHERE deletedAt IS NULL
        ORDER BY (
            SELECT Quote.createdAt > Shown.createdAt
                OR (Quote.createdAt = Shown.createdAt AND Quote.id > Shown.id)
            FROM Quote AS Shown WHERE Shown.id = :currentQuoteId
        ) DESC, createdAt, id
        LIMIT 1
        """,
    )
    suspend fun findNext(currentQuoteId: String): QuoteWithBookRow?

    @Query("SELECT id FROM Quote WHERE id IN (:quoteIds)")
    suspend fun findExistingIds(quoteIds: List<String>): List<String>

    @Query("SELECT COALESCE(MAX(savedOrder), -1) + 1 FROM Quote")
    suspend fun nextSavedOrder(): Long

    @Insert
    suspend fun insert(quotes: List<QuoteEntity>)

    @Update
    suspend fun update(quote: QuoteEntity)

    @Query("UPDATE Quote SET deletedAt = :deletionId WHERE id = :quoteId AND deletedAt IS NULL")
    suspend fun hide(quoteId: String, deletionId: Long)

    @Query("SELECT deletedAt FROM Quote WHERE id = :quoteId")
    suspend fun findDeletionId(quoteId: String): Long?

    @Query("UPDATE Quote SET deletedAt = NULL WHERE id = :quoteId")
    suspend fun restore(quoteId: String)

    @Query("SELECT deletedAt FROM Quote WHERE id IN (:quoteIds) AND deletedAt IS NOT NULL")
    suspend fun findDeletionIds(quoteIds: List<String>): List<Long>

    @Query("UPDATE Quote SET deletedAt = NULL WHERE id IN (:quoteIds) AND deletedAt IS NOT NULL")
    suspend fun restore(quoteIds: List<String>): Int

    // 그사이 되돌렸거나 다시 지웠다면 번호가 달라 지우지 않는다.
    @Query("DELETE FROM Quote WHERE id = :quoteId AND deletedAt = :deletionId")
    suspend fun purge(quoteId: String, deletionId: Long): Int

    @Query("SELECT deletedAt FROM Quote WHERE bookId = :bookId AND deletedAt IS NOT NULL")
    suspend fun findDeletionIdsOfBook(bookId: String): List<Long>

    @Query("SELECT deletedAt FROM Quote WHERE deletedAt IS NOT NULL")
    suspend fun findDeletionIds(): List<Long>

    @Query("DELETE FROM Quote")
    suspend fun deleteAll()
}
