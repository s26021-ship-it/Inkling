package com.project.inkling.data.repository

import com.project.inkling.domain.Book
import com.project.inkling.domain.BookInfo
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.BookWithQuoteCount
import com.project.inkling.domain.NewBook
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface BookRepository {
    // 제목이나 저자에 검색어가 들어 있는 책을 문장 수와 함께 관찰한다.
    fun observeBooks(
        query: String = "",
        status: ReadingStatus? = null,
        sort: BookSort = BookSort.RECENTLY_ADDED,
    ): Flow<List<BookWithQuoteCount>>

    // 책 한 권을 관찰하고, 없거나 지워지면 null을 보낸다.
    fun observeBook(bookId: String): Flow<Book?>

    // 책장에 있는 모든 책의 수를 관찰한다.
    fun observeBookCount(): Flow<Int>

    // 끝난 날이 그해인 완독 책의 수를 관찰한다.
    fun observeFinishedCount(year: Int): Flow<Int>

    // 검색 결과의 자리(0부터)마다 책장에 있는 같은 판의 책 id를 관찰한다. 없는 자리는 빠진다.
    fun observeShelfMatches(results: List<BookSearchResult>): Flow<Map<Int, String>>

    // 책 한 권을 한 번 읽는다.
    suspend fun getBook(bookId: String): Book?

    // 직접 등록할 때 알려 줄, 제목과 저자가 같은 책을 찾는다.
    suspend fun findSameBooks(title: String, author: String): List<BookWithQuoteCount>

    // 새 책을 책장에 담는다.
    suspend fun addBook(newBook: NewBook): AddBookResult

    // 책 정보를 고친다.
    suspend fun updateBookInfo(bookId: String, bookInfo: BookInfo): UpdateResult

    // 독서 상태를 바꾸고 되돌릴 때 쓸 이전 기록을 돌려준다. 책이 없으면 null이다.
    suspend fun changeReadingStatus(bookId: String, status: ReadingStatus): ReadingRecord?

    // 상태를 바꾸기 전의 독서 기록으로 되돌린다.
    suspend fun restoreReadingRecord(bookId: String, record: ReadingRecord): UpdateResult

    // 감상 기록 화면의 내용을 저장한다. 완독인데 끝난 날이 비어 있어도 채우지 않는다.
    // [rating]은 0.5 단위를 1~10으로 담고, 0과 null은 별점 없음이다.
    suspend fun saveReview(
        bookId: String,
        status: ReadingStatus,
        rating: Int?,
        startDate: LocalDate?,
        endDate: LocalDate?,
        review: String?,
    ): SaveReviewResult

    // 책과 딸린 문장, 오늘의 문장 이력, 마지막에 고른 책을 한 번에 지운다.
    suspend fun deleteBook(bookId: String): DeleteResult
}
