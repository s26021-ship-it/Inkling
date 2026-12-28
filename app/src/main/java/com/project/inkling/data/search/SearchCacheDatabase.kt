package com.project.inkling.data.search

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteDatabase
import com.project.inkling.data.db.truncateWal
import com.project.inkling.domain.CurrentTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Entity(tableName = "search_page", primaryKeys = ["query", "field", "page"])
internal data class SearchPageEntity(
    val query: String,
    val field: String,
    val page: Int,
    val content: String,
    val isEmpty: Boolean,
    // UTC 밀리초
    val savedAt: Long,
) {
    // 검색어와 결과는 로그에 남을 수 있는 문자열에 넣지 않는다.
    override fun toString() = "SearchPageEntity(field=$field, page=$page, savedAt=$savedAt)"
}

@Dao
internal interface SearchPageDao {
    @Query("SELECT * FROM search_page WHERE `query` = :query AND field = :field AND page = :page")
    suspend fun find(query: String, field: String, page: Int): SearchPageEntity?

    @Transaction
    suspend fun store(entity: SearchPageEntity, cutoff: Long, maxQueryCount: Int) {
        upsert(entity)
        deleteOutside(cutoff, entity.savedAt)
        keepLatestQueries(maxQueryCount)
    }

    @Upsert
    suspend fun upsert(entity: SearchPageEntity)

    // 기기 시계를 뒤로 돌려 미래가 된 것도 지운다.
    @Query("DELETE FROM search_page WHERE savedAt < :cutoff OR savedAt > :now")
    suspend fun deleteOutside(cutoff: Long, now: Long)

    // 행이 아니라 검색어 수로 제한한다. 한 검색어가 여러 쪽을 가진다.
    @Query(
        """
        DELETE FROM search_page WHERE `query` NOT IN (
            SELECT `query` FROM search_page
            GROUP BY `query` ORDER BY MAX(savedAt) DESC LIMIT :maxQueryCount
        )
        """,
    )
    suspend fun keepLatestQueries(maxQueryCount: Int)

    @Query("DELETE FROM search_page")
    suspend fun deleteAll()
}

/** 검색 결과만 담는다. 자동 백업에서 빼려고 inkling.db와 파일을 나눈다. */
@Database(entities = [SearchPageEntity::class], version = 1)
internal abstract class SearchCacheDatabase : RoomDatabase() {
    abstract fun searchPageDao(): SearchPageDao

    // 다른 연결이 읽는 중이라 다 비우지 못하면 false다.
    suspend fun eraseFromWal(): Boolean =
        withContext(Dispatchers.IO) { openHelper.writableDatabase.truncateWal() }

    // 닫은 뒤에는 이 객체로 읽거나 쓸 수 없다. WAL 파일도 함께 지운다.
    suspend fun closeAndDelete(context: Context) {
        withContext(Dispatchers.IO) {
            val fileName = openHelper.databaseName
            try {
                close()
            } finally {
                if (fileName != null) context.deleteDatabase(fileName)
            }
        }
    }

    companion object {
        fun create(
            context: Context,
            currentTime: CurrentTime,
            fileName: String = "cache.db",
        ): SearchCacheDatabase =
            Room.databaseBuilder(context, SearchCacheDatabase::class.java, fileName)
                // 다시 받을 수 있는 내용이라 구조가 바뀌면 옮기지 않고 비운다.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .addCallback(CleanUpOnOpen(currentTime))
                .build()
    }
}

/** 기한이 지난 검색어를 지우고, 지난 실행이 비우지 못한 WAL을 비운다. */
private class CleanUpOnOpen(private val currentTime: CurrentTime) : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        try {
            val now = currentTime.now()
            db.execSQL(
                "DELETE FROM search_page WHERE savedAt <= ? OR savedAt > ? " +
                    "OR (isEmpty = 1 AND savedAt <= ?)",
                arrayOf<Any>(
                    now.minus(KEEP_DURATION).toEpochMilli(),
                    now.toEpochMilli(),
                    now.minus(EMPTY_KEEP_DURATION).toEpochMilli(),
                ),
            )
            db.truncateWal()
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            // 정리하지 못해도 읽을 때 기한을 다시 본다. 다음에 열 때 또 지운다.
        }
    }
}
