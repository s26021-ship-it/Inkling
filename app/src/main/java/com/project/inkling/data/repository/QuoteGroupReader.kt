package com.project.inkling.data.repository

import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteQuery
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.db.QuoteWithBookRow
import com.project.inkling.data.db.RecordQueries
import com.project.inkling.data.db.toQuoteWithBook
import com.project.inkling.domain.QuoteSort
import com.project.inkling.domain.QuoteWithBook
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** 문장 목록을 위에서부터 [QuoteGroupRequest.rowLimit]개까지만 읽는다. */
internal class QuoteGroupReader(private val database: InklingDatabase) {
    private val quoteDao = database.quoteDao()

    // 개수와 문장이 어긋나지 않도록 한 트랜잭션에서 읽는다.
    suspend fun read(request: QuoteGroupRequest, zone: ZoneId): LoadedQuoteGroups {
        return database.withTransaction {
            val page = Page(request)
            when (request.sort) {
                QuoteSort.LATEST -> readMonths(page, zone)
                QuoteSort.BOOK -> readBooks(page)
            }
            LoadedQuoteGroups(quoteDao.count(), page.groups, page.hasMore)
        }
    }

    // 문장이 있는 달만 최근부터 찾아 간다. 달마다 따로 물어 달이 많아도 바인드 수가 늘지 않는다.
    private suspend fun readMonths(page: Page, zone: ZoneId) {
        val query = page.request.query
        var before: Long? = null
        while (true) {
            val newestTime = quoteDao.findNumber(RecordQueries.newestTime(query, before)) ?: return
            if (page.isFull) {
                page.hasMore = true
                return
            }
            val month = YearMonth.from(Instant.ofEpochMilli(newestTime).atZone(zone))
            val period = month.toMillisRange(zone)
            val totalCount = quoteDao.findNumber(RecordQueries.countInPeriod(period, query)) ?: 0
            page.add(QuoteGroupHeading.Month(month), totalCount.toInt()) { limit ->
                RecordQueries.quotesInPeriod(period, query, limit)
            }
            before = period.start
        }
    }

    // 묶음마다 문장이 하나는 있어, 읽을 문장 수보다 하나 많은 묶음이면 더 있는지까지 알 수 있다.
    private suspend fun readBooks(page: Page) {
        val query = page.request.query
        val bookCounts = quoteDao.findBookCounts(
            RecordQueries.countsByBook(query, limit = page.request.rowLimit + 1),
        )
        bookCounts.forEach { (bookId, title, quoteCount) ->
            if (page.isFull) {
                page.hasMore = true
                return
            }
            page.add(QuoteGroupHeading.Book(bookId, title), quoteCount) { limit ->
                RecordQueries.quotesOfBook(bookId, query, limit)
            }
        }
    }

    private suspend fun Page.add(
        heading: QuoteGroupHeading,
        totalCount: Int,
        createQuery: (limit: Int) -> SupportSQLiteQuery,
    ) {
        val openCount = request.openSize(heading.key, totalCount)
        val quotes: List<QuoteWithBook> = quoteDao
            .findWithBooks(createQuery(minOf(openCount, remainingRows)))
            .map(QuoteWithBookRow::toQuoteWithBook)
        groups += LoadedQuoteGroup(heading, totalCount, openCount, quotes)
        remainingRows -= quotes.size
        if (quotes.size < openCount) hasMore = true
    }

    private class Page(val request: QuoteGroupRequest) {
        val groups = mutableListOf<LoadedQuoteGroup>()
        var remainingRows = request.rowLimit
        var hasMore = false

        val isFull: Boolean
            get() = remainingRows <= 0
    }
}
