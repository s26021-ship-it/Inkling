package com.project.inkling.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @RawQuery(observedEntities = [BookEntity::class, QuoteEntity::class])
    fun observeWithCounts(query: SupportSQLiteQuery): Flow<List<BookWithCountRow>>

    @RawQuery
    suspend fun findWithCounts(query: SupportSQLiteQuery): List<BookWithCountRow>

    @Query("SELECT * FROM Book ORDER BY createdAt DESC, id")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM Book WHERE id = :bookId")
    fun observe(bookId: String): Flow<BookEntity?>

    @Query("SELECT COUNT(*) FROM Book")
    fun observeCount(): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM Book
        WHERE status = :status AND endDate BETWEEN :firstDate AND :lastDate
        """,
    )
    fun observeCount(status: String, firstDate: String, lastDate: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM Book")
    suspend fun count(): Int

    @Query("SELECT * FROM Book ORDER BY createdAt, id")
    suspend fun findAll(): List<BookEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM Book WHERE id = :bookId)")
    fun observeExists(bookId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM Book WHERE id = :bookId)")
    suspend fun exists(bookId: String): Boolean

    @Query("SELECT * FROM Book WHERE id = :bookId")
    suspend fun find(bookId: String): BookEntity?

    // 이미 있으면 그대로 두고 -1을 돌려준다.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Query("DELETE FROM Book WHERE id = :bookId")
    suspend fun delete(bookId: String): Int

    @Query("DELETE FROM Book")
    suspend fun deleteAll()
}
