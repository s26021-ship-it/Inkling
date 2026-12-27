package com.project.inkling.data.repository

import androidx.room.withTransaction
import com.project.inkling.data.db.BookEntity
import com.project.inkling.data.db.BookWithCountRow
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.db.RecordQueries
import com.project.inkling.data.db.toBook
import com.project.inkling.data.db.toBookWithQuoteCount
import com.project.inkling.data.db.toEntity
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookInfo
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.BookWithQuoteCount
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.NewBook
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.domain.changedTo
import com.project.inkling.domain.isSameTitleAndAuthor
import com.project.inkling.domain.isValidReadingPeriod
import com.project.inkling.domain.matchShelfBooks
import com.project.inkling.domain.readingRecord
import java.time.LocalDate
import java.time.Year
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomBookRepository(
    private val database: InklingDatabase,
    private val quoteDeletions: QuoteDeletions,
    private val currentTime: CurrentTime,
) : BookRepository, BookPresence {
    private val bookDao = database.bookDao()

    override fun observeBooks(
        query: String,
        status: ReadingStatus?,
        sort: BookSort,
    ): Flow<List<BookWithQuoteCount>> {
        return bookDao.observeWithCounts(RecordQueries.books(query, status, sort))
            .distinctUntilChanged()
            .map { rows -> rows.map(BookWithCountRow::toBookWithQuoteCount) }
    }

    override fun observeBook(bookId: String): Flow<Book?> {
        return bookDao.observe(bookId)
            .distinctUntilChanged()
            .map { entity -> entity?.toBook() }
    }

    override fun observeBookCount(): Flow<Int> = bookDao.observeCount().distinctUntilChanged()

    override fun observeFinishedCount(year: Int): Flow<Int> {
        return bookDao
            .observeCount(
                status = ReadingStatus.FINISHED.name,
                firstDate = Year.of(year).atDay(1).toString(),
                lastDate = LocalDate.of(year, 12, 31).toString(),
            )
            .distinctUntilChanged()
    }

    override fun observeShelfMatches(results: List<BookSearchResult>): Flow<Map<Int, String>> {
        return bookDao.observeAll()
            .map { shelfBooks -> matchShelfBooks(results, shelfBooks.map(BookEntity::toBook)) }
            .distinctUntilChanged()
    }

    override suspend fun getBook(bookId: String): Book? = bookDao.find(bookId)?.toBook()

    override suspend fun findSameBooks(title: String, author: String): List<BookWithQuoteCount> {
        return bookDao.findWithCounts(RecordQueries.books())
            .map(BookWithCountRow::toBookWithQuoteCount)
            .filter { (book, _) -> isSameTitleAndAuthor(book, title, author) }
    }

    override suspend fun addBook(newBook: NewBook): AddBookResult {
        val book = newBook.toBook(addedAt = currentTime.now())
        val rowId = bookDao.insertIfAbsent(book.toEntity())
        return if (rowId == IGNORED_ROW_ID) AddBookResult.AlreadyAdded else AddBookResult.Added
    }

    override suspend fun updateBookInfo(bookId: String, bookInfo: BookInfo): UpdateResult {
        val updatedAt = currentTime.now()
        return updateBook(bookId) { book -> book.withInfo(bookInfo, updatedAt) }.toUpdateResult()
    }

    override suspend fun changeReadingStatus(
        bookId: String,
        status: ReadingStatus,
    ): ReadingRecord? {
        val today = currentTime.today()
        val updatedAt = currentTime.now()
        val previousBook = updateBook(bookId) { book ->
            book.withReadingRecord(book.readingRecord.changedTo(status, today), updatedAt)
        }
        return previousBook?.readingRecord
    }

    override suspend fun restoreReadingRecord(
        bookId: String,
        record: ReadingRecord,
    ): UpdateResult {
        val updatedAt = currentTime.now()
        return updateBook(bookId) { book -> book.withReadingRecord(record, updatedAt) }
            .toUpdateResult()
    }

    override suspend fun saveReview(
        bookId: String,
        status: ReadingStatus,
        rating: Int?,
        startDate: LocalDate?,
        endDate: LocalDate?,
        review: String?,
    ): SaveReviewResult {
        // 별점 입력은 지운 상태를 0으로 돌려주고, 저장할 때는 빈 값으로 둔다.
        val savedRating = rating.takeUnless { it == 0 }
        if (savedRating != null && savedRating !in Book.RATING_RANGE) {
            return SaveReviewResult.InvalidRating
        }
        if (!isValidReadingPeriod(startDate, endDate)) return SaveReviewResult.InvalidPeriod

        val savedAt = currentTime.now()
        val previousBook = updateBook(bookId) { book ->
            book.withReview(status, savedRating, startDate, endDate, review, savedAt)
        }
        return if (previousBook == null) SaveReviewResult.NotFound else SaveReviewResult.Saved
    }

    // 딸린 문장과 오늘의 문장 기록은 외래 키가 함께 지우고, 마지막에 고른 책은 설정이 읽을 때 걸러 낸다.
    override suspend fun deleteBook(bookId: String): DeleteResult = quoteDeletions.eraseInOrder {
        val (deletedCount, deletionIds) = database.withTransaction {
            val pendingIds = database.quoteDao().findDeletionIdsOfBook(bookId)
            bookDao.delete(bookId) to pendingIds
        }
        quoteDeletions.cancelPurges(deletionIds)
        if (deletedCount == 0) DeleteResult.NotFound else DeleteResult.Deleted
    }

    override suspend fun hasBook(bookId: String): Boolean = bookDao.exists(bookId)

    override fun observeHasBook(bookId: String): Flow<Boolean> {
        return bookDao.observeExists(bookId).distinctUntilChanged()
    }

    // 고치기 전의 책을 돌려주고, 책이 없으면 null이다.
    private suspend fun updateBook(bookId: String, change: (Book) -> Book): Book? {
        return database.withTransaction {
            val book = bookDao.find(bookId)?.toBook()
            if (book != null) bookDao.update(change(book).toEntity())
            book
        }
    }

    private fun Book?.toUpdateResult(): UpdateResult {
        return if (this == null) UpdateResult.NotFound else UpdateResult.Updated
    }

    private companion object {
        const val IGNORED_ROW_ID = -1L
    }
}
