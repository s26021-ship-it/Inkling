package com.project.inkling.data.repository

import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.DailyPick
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.NewQuote
import com.project.inkling.domain.Quote
import com.project.inkling.domain.QuoteSort
import com.project.inkling.domain.QuoteWithBook
import com.project.inkling.domain.nextQuoteAfter
import com.project.inkling.domain.pickDailyQuote
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow

class InMemoryQuoteRepository(
    private val recordStore: InMemoryRecordStore,
    private val currentTime: CurrentTime,
) : QuoteRepository {
    override fun observeQuotes(query: String, sort: QuoteSort): Flow<List<QuoteWithBook>> {
        return recordStore.observe { recordState -> recordState.findQuotes(query, sort) }
    }

    override fun observeQuoteGroups(request: QuoteGroupRequest): Flow<LoadedQuoteGroups> {
        return recordStore.observe { recordState ->
            val zone = currentTime.zone()
            val groupedQuotes = recordState.findQuotes(request.query, request.sort)
                .groupBy { quoteWithBook -> quoteWithBook.groupHeading(request.sort, zone) }
            var remainingRows = request.rowLimit
            var hasMore = false
            val groups = groupedQuotes.mapNotNull { (heading, quotes) ->
                val openCount = request.openSize(heading.key, quotes.size)
                val loadedQuotes = quotes.take(minOf(openCount, remainingRows))
                remainingRows -= loadedQuotes.size
                if (loadedQuotes.size < openCount) hasMore = true
                LoadedQuoteGroup(heading, quotes.size, openCount, loadedQuotes)
                    .takeIf { loadedQuotes.isNotEmpty() }
            }
            LoadedQuoteGroups(recordState.visibleQuotes.size, groups, hasMore)
        }
    }

    override fun observeBookQuotes(bookId: String, sort: BookQuoteSort): Flow<List<Quote>> {
        return recordStore.observe { recordState ->
            recordState.visibleQuotes
                .filter { storedQuote -> storedQuote.quote.bookId == bookId }
                .sortedWith(sort.toComparator())
                .map(StoredQuote::quote)
        }
    }

    override fun observeRecentQuotes(limit: Int): Flow<List<QuoteWithBook>> {
        return recordStore.observe { recordState ->
            recordState.visibleQuotes
                .sortedWith(LATEST_QUOTES)
                .take(limit)
                .map { storedQuote -> recordState.withBook(storedQuote.quote) }
        }
    }

    override fun observeQuote(quoteId: String): Flow<QuoteWithBook?> {
        return recordStore.observe { recordState ->
            recordState.visibleQuote(quoteId)
                ?.let { storedQuote -> recordState.withBook(storedQuote.quote) }
        }
    }

    override fun observeQuoteCount(): Flow<Int> {
        return recordStore.observe { recordState -> recordState.visibleQuotes.size }
    }

    override fun observeQuoteCount(month: YearMonth): Flow<Int> {
        return recordStore.observe { recordState ->
            val period = month.toMillisRange(currentTime.zone())
            recordState.visibleQuotes.count { storedQuote ->
                storedQuote.quote.createdAt.toEpochMilli() in period
            }
        }
    }

    override fun observeDailyQuote(): Flow<DailyQuoteState> {
        return recordStore.observe {
            val zone = currentTime.zone()
            val today = currentTime.today()
            // 동시에 구독해도 같은 문장이 되도록 고르기와 기록을 한 번에 한다.
            recordStore.update { recordState ->
                val pickedState = recordState.withDailyPick(today, zone)
                pickedState returning pickedState.dailyQuoteState(today, zone)
            }
        }
    }

    override suspend fun nextQuote(currentQuoteId: String): QuoteWithBook? {
        val recordState = recordStore.currentState
        val visibleQuotes = recordState.visibleQuotes.map(StoredQuote::quote)
        // 보고 있던 문장이 삭제 대기 중이어도 그 자리에서 이어 간다.
        val currentQuote = recordState.quotes[currentQuoteId]?.quote
        val nextQuote = if (currentQuote == null) {
            visibleQuotes.minWithOrNull(compareBy(Quote::createdAt, Quote::id))
        } else {
            nextQuoteAfter(currentQuote, visibleQuotes)
        }
        return nextQuote?.let { quote -> recordState.withBook(quote) }
    }

    override suspend fun addQuotes(bookId: String, newQuotes: List<NewQuote>): AddQuotesResult {
        val savedAt = currentTime.now()
        return recordStore.update { recordState ->
            if (bookId !in recordState.books) {
                recordState returning AddQuotesResult.BookNotFound
            } else {
                val addedQuotes = newQuotes
                    .distinctBy(NewQuote::id)
                    .filterNot { newQuote -> newQuote.id in recordState.quotes }
                    .mapIndexed { index, newQuote ->
                        StoredQuote(
                            quote = newQuote.toQuote(bookId, savedAt),
                            savedOrder = recordState.nextSavedOrder + index,
                        )
                    }
                recordState.copy(
                    quotes = recordState.quotes +
                        addedQuotes.associateBy { storedQuote -> storedQuote.quote.id },
                    nextSavedOrder = recordState.nextSavedOrder + addedQuotes.size,
                ) returning AddQuotesResult.Added(addedQuotes.size)
            }
        }
    }

    override suspend fun updateQuote(
        quoteId: String,
        bookId: String,
        text: String,
        page: Int?,
        thought: String?,
    ): UpdateQuoteResult {
        val updatedAt = currentTime.now()
        return recordStore.update { recordState ->
            val storedQuote = recordState.visibleQuote(quoteId)
            if (storedQuote == null) {
                recordState returning UpdateQuoteResult.NotFound
            } else if (bookId !in recordState.books) {
                recordState returning UpdateQuoteResult.BookNotFound
            } else {
                val updatedQuote = storedQuote.quote
                    .copy(bookId = bookId, text = text, page = page, updatedAt = updatedAt)
                    .withThought(thought, updatedAt)
                recordState.saveQuote(storedQuote.copy(quote = updatedQuote)) returning
                    UpdateQuoteResult.Updated
            }
        }
    }

    override suspend fun updateThought(quoteId: String, thought: String?): UpdateResult {
        val updatedAt = currentTime.now()
        return recordStore.update { recordState ->
            val storedQuote = recordState.visibleQuote(quoteId)
            if (storedQuote == null) {
                recordState returning UpdateResult.NotFound
            } else {
                val updatedQuote = storedQuote.quote
                    .copy(updatedAt = updatedAt)
                    .withThought(thought, updatedAt)
                recordState.saveQuote(storedQuote.copy(quote = updatedQuote)) returning
                    UpdateResult.Updated
            }
        }
    }

    override suspend fun deleteQuote(quoteId: String, undoWindow: Duration): DeleteQuoteResult {
        val deletionToken = recordStore.createDeletionToken()
        val zone = currentTime.zone()
        val today = currentTime.today()
        val deleteResult = recordStore.update { recordState ->
            val storedQuote = recordState.visibleQuote(quoteId)
            if (storedQuote == null) {
                recordState returning DeleteQuoteResult.NotFound
            } else {
                // 숨기기 전에 오늘의 문장을 정해 둔다. 이 문장이 뽑힐 차례였다면 되돌렸을 때 돌아온다.
                recordState
                    .withDailyPick(today, zone)
                    .saveQuote(storedQuote.copy(deletionToken = deletionToken)) returning
                    DeleteQuoteResult.Deleted(deletionToken)
            }
        }
        if (deleteResult is DeleteQuoteResult.Deleted && undoWindow.isFinite()) {
            recordStore.schedulePurge(quoteId, deletionToken, undoWindow + PURGE_MARGIN)
        }
        return deleteResult
    }

    override fun confirmDelete(quoteId: String, deletionId: Long) {
        recordStore.purgeQuote(quoteId, deletionToken = deletionId)
        recordStore.cancelPurges(listOf(deletionId))
    }

    override suspend fun restoreQuote(quoteId: String): Boolean {
        val deletionToken = recordStore.update { recordState ->
            val storedQuote = recordState.quotes[quoteId]
            val pendingToken = storedQuote?.deletionToken
            if (pendingToken == null) {
                recordState returning null
            } else {
                recordState.saveQuote(storedQuote.copy(deletionToken = null)) returning pendingToken
            }
        }
        recordStore.cancelPurges(listOfNotNull(deletionToken))
        return deletionToken != null
    }
}

private fun RecordState.findQuotes(query: String, sort: QuoteSort): List<QuoteWithBook> {
    val quoteOrder = when (sort) {
        QuoteSort.LATEST -> LATEST_QUOTES
        QuoteSort.BOOK -> quotesByBook(books)
    }
    return visibleQuotes
        .sortedWith(quoteOrder)
        .map { storedQuote -> withBook(storedQuote.quote) }
        .filter { (quote, book) ->
            matchesQuery(query, quote.text, quote.thought, book.title, book.author)
        }
}

private fun RecordState.withDailyPick(today: LocalDate, zone: ZoneId): RecordState {
    if (today in dailyPicks) return this
    val pickedQuote = pickDailyQuote(
        quotes = visibleQuotes.map(StoredQuote::quote),
        pastPicks = dailyPicks.map { (date, quoteId) -> DailyPick(date, quoteId) },
        today = today,
        zone = zone,
    ) ?: return this
    return copy(dailyPicks = dailyPicks + (today to pickedQuote.id))
}

private fun RecordState.dailyQuoteState(today: LocalDate, zone: ZoneId): DailyQuoteState {
    val pickedQuoteId = dailyPicks[today] ?: return DailyQuoteState.None
    // 고른 문장이 삭제 대기 중이면 완전히 지운 뒤와 같은 방법으로 다음 문장을 미리 고른다.
    // 기록은 바꾸지 않아 되돌리면 원래 문장이 돌아온다.
    val pickedQuote = visibleQuote(pickedQuoteId)
        ?: return withoutQuotes(setOf(pickedQuoteId))
            .withDailyPick(today, zone)
            .dailyQuoteState(today, zone)
    return DailyQuoteState.Shown(today, withBook(pickedQuote.quote))
}
