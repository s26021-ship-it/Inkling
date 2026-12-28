package com.project.inkling.data.cover

import androidx.room.withTransaction
import com.project.inkling.data.db.InklingDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal data class BookCoverRecord(
    val bookId: String,
    val coverUrl: String?,
    val coverFile: String?,
)

/** 책장에 적힌 표지. */
internal interface CoverRecords {
    // 책마다 적힌 표지가 바뀌면 알린다. 나중에 담은 책이 앞이다.
    fun observeAll(): Flow<List<BookCoverRecord>>

    // 지금 적힌 표지를 새로 읽는다.
    suspend fun readAll(): List<BookCoverRecord>

    // 책이 있고 표지 주소가 [coverUrl] 그대로일 때만 파일 이름을 적고 true를 돌려준다.
    suspend fun saveFile(bookId: String, coverUrl: String, coverFile: String): Boolean
}

internal class RoomCoverRecords(private val database: InklingDatabase) : CoverRecords {
    private val bookDao = database.bookDao()

    // 이상한 값이 든 책 때문에 멈추지 않도록 Book으로 바꾸지 않는다.
    override fun observeAll(): Flow<List<BookCoverRecord>> {
        return bookDao.observeAll()
            .map { books ->
                books.map { book -> BookCoverRecord(book.id, book.coverUrl, book.coverFile) }
            }
            .distinctUntilChanged()
    }

    override suspend fun readAll(): List<BookCoverRecord> = observeAll().first()

    override suspend fun saveFile(bookId: String, coverUrl: String, coverFile: String): Boolean {
        return database.withTransaction {
            val book = bookDao.find(bookId)
            if (book == null || book.coverUrl != coverUrl) {
                false
            } else {
                // 사용자가 고친 것이 아니므로 updatedAt은 그대로 둔다.
                bookDao.update(book.copy(coverFile = coverFile))
                true
            }
        }
    }
}
