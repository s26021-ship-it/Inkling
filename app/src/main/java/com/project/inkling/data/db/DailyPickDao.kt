package com.project.inkling.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface DailyPickDao {
    // 그날 고른 문장이 삭제 대기 중이면 null이다.
    @Transaction
    @Query(
        """
        SELECT Quote.* FROM DailyPick INNER JOIN Quote ON Quote.id = DailyPick.quoteId
        WHERE DailyPick.date = :date AND Quote.deletedAt IS NULL
        """,
    )
    suspend fun findVisibleQuote(date: String): QuoteWithBookRow?

    @Query("SELECT COUNT(*) FROM DailyPick")
    suspend fun count(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM DailyPick WHERE date = :date)")
    suspend fun exists(date: String): Boolean

    @Query(
        """
        SELECT DailyPick.* FROM DailyPick INNER JOIN Quote ON Quote.id = DailyPick.quoteId
        WHERE Quote.deletedAt IS NULL ORDER BY DailyPick.date
        """,
    )
    suspend fun findAllOfVisibleQuotes(): List<DailyPickEntity>

    // 순서는 domain의 pickDailyQuote와 같다.
    // 오늘 전에 저장한 문장, 보여 준 적 없는 문장, 가장 오래전에 보여 준 문장, 먼저 저장한 문장 순이다.
    @Transaction
    @Query(
        """
        SELECT Quote.* FROM Quote LEFT JOIN (
            SELECT quoteId, MAX(date) AS lastDate FROM DailyPick GROUP BY quoteId
        ) AS Shown ON Shown.quoteId = Quote.id
        WHERE Quote.deletedAt IS NULL
        ORDER BY (Quote.createdAt >= :todayStart), Shown.lastDate IS NOT NULL, Shown.lastDate,
            Quote.createdAt, Quote.id
        LIMIT 1
        """,
    )
    suspend fun findCandidate(todayStart: Long): QuoteWithBookRow?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(dailyPick: DailyPickEntity)

    @Query("DELETE FROM DailyPick")
    suspend fun deleteAll()
}
