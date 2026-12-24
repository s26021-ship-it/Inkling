package com.project.inkling.data.repository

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
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

class InMemoryBookRepository(
    private val recordStore: InMemoryRecordStore,
    private val currentTime: CurrentTime,
) : BookRepository {
    override fun observeBooks(
        query: String,
        status: ReadingStatus?,
        sort: BookSort,
    ): Flow<List<BookWithQuoteCount>> {
        return recordStore.observe { recordState ->
            val selectedBooks = recordState.books.values
                .filter { book -> status == null || book.status == status }
                .filter { book -> matchesQuery(query, book.title, book.author) }
                .sortedWith(sort.toComparator())
            recordState.withQuoteCounts(selectedBooks)
        }
    }

    override fun observeBook(bookId: String): Flow<Book?> {
        return recordStore.observe { recordState -> recordState.books[bookId] }
    }

    override fun observeBookCount(): Flow<Int> {
        return recordStore.observe { recordState -> recordState.books.size }
    }

    override fun observeFinishedCount(year: Int): Flow<Int> {
        return recordStore.observe { recordState ->
            recordState.books.values.count { book ->
                book.status == ReadingStatus.FINISHED && book.endDate?.year == year
            }
        }
    }

    override fun observeShelfMatches(results: List<BookSearchResult>): Flow<Map<Int, String>> {
        return recordStore.observe { recordState ->
            matchShelfBooks(
                searchResults = results,
                shelfBooks = recordState.books.values.sortedWith(RECENTLY_ADDED_BOOKS),
            )
        }
    }

    override suspend fun getBook(bookId: String): Book? = recordStore.currentState.books[bookId]

    override suspend fun findSameBooks(title: String, author: String): List<BookWithQuoteCount> {
        val recordState = recordStore.currentState
        val sameBooks = recordState.books.values
            .filter { book -> isSameTitleAndAuthor(book, title, author) }
            .sortedWith(RECENTLY_ADDED_BOOKS)
        return recordState.withQuoteCounts(sameBooks)
    }

    override suspend fun addBook(newBook: NewBook): AddBookResult {
        val book = newBook.toBook(addedAt = currentTime.now())
        return recordStore.update { recordState ->
            if (book.id in recordState.books) {
                recordState returning AddBookResult.AlreadyAdded
            } else {
                recordState.saveBook(book) returning AddBookResult.Added
            }
        }
    }

    override suspend fun updateBookInfo(bookId: String, bookInfo: BookInfo): UpdateResult {
        val updatedAt = currentTime.now()
        return updateBook(bookId) { book ->
            book.copy(
                title = bookInfo.title,
                author = bookInfo.author,
                publisher = bookInfo.publisher.blankToNull(),
                publishYear = bookInfo.publishYear,
                pageCount = bookInfo.pageCount,
                // 색을 고르면 표지 이미지를 버린 것이다.
                coverUrl = book.coverUrl.takeIf { bookInfo.coverColor == null },
                coverFile = book.coverFile.takeIf { bookInfo.coverColor == null },
                coverColor = bookInfo.coverColor ?: book.coverColor,
                updatedAt = updatedAt,
            )
        }
    }

    override suspend fun changeReadingStatus(
        bookId: String,
        status: ReadingStatus,
    ): ReadingRecord? {
        val today = currentTime.today()
        val updatedAt = currentTime.now()
        return recordStore.update { recordState ->
            val book = recordState.books[bookId]
            if (book == null) {
                recordState returning null
            } else {
                val changedBook = book.withReadingRecord(
                    record = book.readingRecord.changedTo(status, today),
                    updatedAt = updatedAt,
                )
                recordState.saveBook(changedBook) returning book.readingRecord
            }
        }
    }

    override suspend fun restoreReadingRecord(
        bookId: String,
        record: ReadingRecord,
    ): UpdateResult {
        val updatedAt = currentTime.now()
        return updateBook(bookId) { book -> book.withReadingRecord(record, updatedAt) }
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
        val newReview = review.blankToNull()
        val updateResult = updateBook(bookId) { book ->
            book.copy(
                status = status,
                rating = savedRating,
                startDate = startDate,
                endDate = endDate,
                review = newReview,
                reviewedAt = when (newReview) {
                    null -> null
                    book.review -> book.reviewedAt
                    else -> savedAt
                },
                updatedAt = savedAt,
            )
        }
        return when (updateResult) {
            UpdateResult.Updated -> SaveReviewResult.Saved
            UpdateResult.NotFound -> SaveReviewResult.NotFound
        }
    }

    override suspend fun deleteBook(bookId: String): DeleteResult {
        val removedQuotes = recordStore.update { recordState ->
            if (bookId !in recordState.books) {
                recordState returning null
            } else {
                val bookQuotes = recordState.quotes.values
                    .filter { storedQuote -> storedQuote.quote.bookId == bookId }
                val quoteIds = bookQuotes.map { storedQuote -> storedQuote.quote.id }.toSet()
                val settings = recordState.settings
                recordState.withoutQuotes(quoteIds).copy(
                    books = recordState.books - bookId,
                    settings = settings.copy(
                        lastSelectedBookId = settings.lastSelectedBookId.takeIf { it != bookId },
                    ),
                ) returning bookQuotes
            }
        } ?: return DeleteResult.NotFound

        recordStore.cancelPurges(removedQuotes.mapNotNull(StoredQuote::deletionToken))
        return DeleteResult.Deleted
    }

    private fun updateBook(bookId: String, change: (Book) -> Book): UpdateResult {
        return recordStore.update { recordState ->
            val book = recordState.books[bookId]
            if (book == null) {
                recordState returning UpdateResult.NotFound
            } else {
                recordState.saveBook(change(book)) returning UpdateResult.Updated
            }
        }
    }
}

private fun NewBook.toBook(addedAt: Instant): Book {
    return Book(
        id = id,
        title = title,
        author = author,
        publisher = publisher.blankToNull(),
        publishYear = publishYear,
        pageCount = pageCount,
        isbn13 = isbn13.blankToNull(),
        description = description.blankToNull(),
        source = source,
        coverUrl = coverUrl.blankToNull().takeIf { coverColor == null },
        coverColor = coverColor,
        status = status,
        createdAt = addedAt,
        updatedAt = addedAt,
    )
}

private fun Book.withReadingRecord(record: ReadingRecord, updatedAt: Instant): Book {
    return copy(
        status = record.status,
        startDate = record.startDate,
        endDate = record.endDate,
        updatedAt = updatedAt,
    )
}
