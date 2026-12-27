package com.project.inkling.data.draft

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "draft")
data class DraftEntity(
    @PrimaryKey @ColumnInfo(name = "draft_key") val key: String,
    val formatVersion: Int,
    val content: String,
    // 이 책이 지워지면 함께 지운다.
    val bookId: String?,
    // 마지막으로 고친 때, UTC 밀리초
    val updatedAt: Long,
) {
    // 작성 중인 글은 로그에 남을 수 있는 문자열에 넣지 않는다.
    override fun toString() = "DraftEntity(formatVersion=$formatVersion, updatedAt=$updatedAt)"
}

@Dao
interface DraftDao {
    @Query("SELECT * FROM draft WHERE draft_key = :key")
    suspend fun find(key: String): DraftEntity?

    @Query("SELECT DISTINCT bookId FROM draft WHERE bookId IS NOT NULL")
    suspend fun findBookIds(): List<String>

    @Upsert
    suspend fun upsert(draft: DraftEntity)

    @Query("DELETE FROM draft WHERE draft_key = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM draft WHERE updatedAt < :cutoff AND draft_key NOT IN (:excludedKeys)")
    suspend fun deleteOlderThan(cutoff: Long, excludedKeys: List<String>)

    @Query("DELETE FROM draft WHERE bookId = :bookId AND draft_key NOT IN (:excludedKeys)")
    suspend fun deleteByBook(bookId: String, excludedKeys: List<String>)

    @Query("DELETE FROM draft")
    suspend fun deleteAll()
}

/** 작성 중인 내용만 담는다. 자동 백업에서 빼려고 inkling.db와 파일을 나눈다. */
@Database(entities = [DraftEntity::class], version = 1)
abstract class DraftDatabase : RoomDatabase() {
    protected abstract fun generatedDao(): DraftDao

    fun draftDao(): DraftDao = WalErasingDraftDao(generatedDao(), this)

    companion object {
        fun create(context: Context, fileName: String = "draft.db"): DraftDatabase =
            Room.databaseBuilder(context, DraftDatabase::class.java, fileName)
                .addCallback(DraftWalCallback())
                .build()
    }
}
