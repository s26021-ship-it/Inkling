package com.project.inkling.data.db

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.data.repository.logDeletionProblem

/**
 * DB를 처음 만들 때 [initialRecordsProvider]의 기록을 한 번 넣고, 열 때마다 지난 실행에서 남은 삭제를 끝낸다.
 * DB가 다 열리기 전이라 DAO를 쓰면 멈춘다. 받은 연결로만 읽고 쓴다.
 */
internal class RecordsCallback(
    private val initialRecordsProvider: InitialRecordsProvider,
) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        val records = initialRecordsProvider.createInitialRecords()
        records.books.forEach { book ->
            db.insertRow("Book", book.toEntity().toContentValues())
        }
        records.quotes.forEachIndexed { index, quote ->
            db.insertRow("Quote", quote.toEntity(savedOrder = index.toLong()).toContentValues())
        }
        records.dailyPicks.forEach { dailyPick ->
            val row = ContentValues().apply {
                put("date", dailyPick.date.toString())
                put("quoteId", dailyPick.quoteId)
            }
            db.insertRow("DailyPick", row)
        }
    }

    // Room이 외래 키를 켠 뒤에 불려, 딸린 오늘의 문장 기록도 함께 지워진다.
    override fun onOpen(db: SupportSQLiteDatabase) {
        db.execSQL("DELETE FROM Quote WHERE deletedAt IS NOT NULL")
        try {
            // 지난 실행이 문장을 지우고 WAL을 비우기 전에 끝났을 수 있어, 지울 것이 없어도 비운다.
            if (!db.truncateWal()) logDeletionProblem("checkpoint busy")
        } catch (exception: Exception) {
            // 문장은 이미 지워졌으므로 DB를 여는 일까지 막지 않는다.
            logDeletionProblem("checkpoint failed: ${exception.javaClass.simpleName}")
        }
    }
}

private fun SupportSQLiteDatabase.insertRow(table: String, row: ContentValues) {
    insert(table, SQLiteDatabase.CONFLICT_ABORT, row)
}

private fun BookEntity.toContentValues(): ContentValues = ContentValues().apply {
    put("id", id)
    put("title", title)
    put("author", author)
    put("publisher", publisher)
    put("isbn13", isbn13)
    put("description", description)
    put("publishYear", publishYear)
    put("pageCount", pageCount)
    put("source", source)
    put("coverUrl", coverUrl)
    put("coverFile", coverFile)
    put("coverColor", coverColor)
    put("status", status)
    put("rating", rating)
    put("startDate", startDate)
    put("endDate", endDate)
    put("review", review)
    put("reviewedAt", reviewedAt)
    put("createdAt", createdAt)
    put("updatedAt", updatedAt)
}

private fun QuoteEntity.toContentValues(): ContentValues = ContentValues().apply {
    put("id", id)
    put("bookId", bookId)
    put("text", text)
    put("page", page)
    put("thought", thought)
    put("thoughtAt", thoughtAt)
    put("createdAt", createdAt)
    put("updatedAt", updatedAt)
    put("deletedAt", deletedAt)
    put("savedOrder", savedOrder)
}
