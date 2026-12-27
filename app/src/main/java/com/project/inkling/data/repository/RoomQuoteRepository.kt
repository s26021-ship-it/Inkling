package com.project.inkling.data.repository

import androidx.room.withTransaction
import com.project.inkling.data.db.DailyPickEntity
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.db.QuoteEntity
import com.project.inkling.data.db.QuoteWithBookRow
import com.project.inkling.data.db.RecordQueries
import com.project.inkling.data.db.toEntity
import com.project.inkling.data.db.toQuote
import com.project.inkling.data.db.toQuoteWithBook
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.NewQuote
import com.project.inkling.domain.Quote
import com.project.inkling.domain.QuoteSort
import com.project.inkling.domain.QuoteWithBook
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class RoomQuoteRepository(
    private val database: InklingDatabase,
    private val quoteDeletions: QuoteDeletions,
    private val currentTime: CurrentTime,
    private val applicationScope: CoroutineScope,
) : QuoteRepository {
    private val quoteDao = database.quoteDao()
    private val dailyPickDao = database.dailyPickDao()
    private val quoteGroupReader = QuoteGroupReader(database)

    override fun observeQuotes(query: String, sort: QuoteSort): Flow<List<QuoteWithBook>> {
        return quoteDao.observeWithBooks(RecordQueries.quotes(query, sort))
            .distinctUntilChanged()
            .map { rows -> rows.map(QuoteWithBookRow::toQuoteWithBook) }
    }

    override fun observeQuoteGroups(request: QuoteGroupRequest): Flow<LoadedQuoteGroups> {
        return observeRecords { quoteGroupReader.read(request, currentTime.zone()) }
    }

    override fun observeBookQuotes(bookId: String, sort: BookQuoteSort): Flow<List<Quote>> {
        return quoteDao.observeQuotes(RecordQueries.bookQuotes(bookId, sort))
            .distinctUntilChanged()
            .map { rows -> rows.map(QuoteEntity::toQuote) }
    }

    override fun observeRecentQuotes(limit: Int): Flow<List<QuoteWithBook>> {
        return quoteDao.observeWithBooks(RecordQueries.recentQuotes(limit))
            .distinctUntilChanged()
            .map { rows -> rows.map(QuoteWithBookRow::toQuoteWithBook) }
    }

    override fun observeQuote(quoteId: String): Flow<QuoteWithBook?> {
        return quoteDao.observeWithBooks(RecordQueries.quote(quoteId))
            .map { rows -> rows.firstOrNull()?.toQuoteWithBook() }
            .distinctUntilChanged()
    }

    override fun observeQuoteCount(): Flow<Int> = quoteDao.observeCount().distinctUntilChanged()

    override fun observeQuoteCount(month: YearMonth): Flow<Int> {
        return observeRecords {
            val period = month.toMillisRange(currentTime.zone())
            quoteDao.findNumber(RecordQueries.countInPeriod(period))?.toInt() ?: 0
        }
    }

    override fun observeDailyQuote(): Flow<DailyQuoteState> {
        return observeRecords {
            val zone = currentTime.zone()
            val today = currentTime.today()
            when (val shownQuote = readDailyQuote(today, zone)) {
                null -> DailyQuoteState.None
                else -> DailyQuoteState.Shown(today, shownQuote.toQuoteWithBook())
            }
        }
    }

    override suspend fun nextQuote(currentQuoteId: String): QuoteWithBook? {
        return quoteDao.findNext(currentQuoteId)
            ?.takeUnless { row -> row.quote.id == currentQuoteId }
            ?.toQuoteWithBook()
    }

    override suspend fun addQuotes(bookId: String, newQuotes: List<NewQuote>): AddQuotesResult {
        val savedAt = currentTime.now()
        val distinctQuotes = newQuotes.distinctBy(NewQuote::id)
        return database.withTransaction {
            if (!database.bookDao().exists(bookId)) {
                AddQuotesResult.BookNotFound
            } else {
                val existingIds = distinctQuotes.map(NewQuote::id)
                    .chunked(MAX_BOUND_IDS)
                    .flatMap { quoteIds -> quoteDao.findExistingIds(quoteIds) }
                    .toSet()
                val firstOrder = quoteDao.nextSavedOrder()
                val addedQuotes = distinctQuotes
                    .filterNot { newQuote -> newQuote.id in existingIds }
                    .mapIndexed { index, newQuote ->
                        newQuote.toQuote(bookId, savedAt).toEntity(savedOrder = firstOrder + index)
                    }
                quoteDao.insert(addedQuotes)
                AddQuotesResult.Added(addedQuotes.size)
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
        return database.withTransaction {
            val storedQuote = quoteDao.findVisible(quoteId)
            if (storedQuote == null) {
                UpdateQuoteResult.NotFound
            } else if (!database.bookDao().exists(bookId)) {
                UpdateQuoteResult.BookNotFound
            } else {
                val updatedQuote = storedQuote.toQuote()
                    .copy(bookId = bookId, text = text, page = page, updatedAt = updatedAt)
                    .withThought(thought, updatedAt)
                quoteDao.update(updatedQuote.toEntity(storedQuote.savedOrder))
                UpdateQuoteResult.Updated
            }
        }
    }

    override suspend fun updateThought(quoteId: String, thought: String?): UpdateResult {
        val updatedAt = currentTime.now()
        return database.withTransaction {
            val storedQuote = quoteDao.findVisible(quoteId)
            if (storedQuote == null) {
                UpdateResult.NotFound
            } else {
                val updatedQuote = storedQuote.toQuote()
                    .copy(updatedAt = updatedAt)
                    .withThought(thought, updatedAt)
                quoteDao.update(updatedQuote.toEntity(storedQuote.savedOrder))
                UpdateResult.Updated
            }
        }
    }

    override suspend fun deleteQuote(quoteId: String, undoWindow: Duration): DeleteQuoteResult {
        val deletion = applicationScope.async(start = CoroutineStart.UNDISPATCHED) {
            quoteDeletions.inOrder { hideQuote(quoteId, undoWindow) }
        }
        return try {
            deletion.await()
        } catch (exception: CancellationException) {
            // 번호를 받을 사람이 없어 되돌리거나 확정할 수 없으므로 여기서 끝낸다.
            confirmWhenDeleted(quoteId, deletion)
            throw exception
        }
    }

    override fun confirmDelete(quoteId: String, deletionId: Long) {
        quoteDeletions.confirm(quoteId, deletionId)
    }

    // 부른 화면이 사라져도 되돌리기는 끝낸다.
    override suspend fun restoreQuote(quoteId: String): Boolean {
        return quoteDeletions.inOrderToTheEnd {
            val deletionId = database.withTransaction {
                quoteDao.findDeletionId(quoteId)?.also { quoteDao.restore(quoteId) }
            }
            quoteDeletions.cancelPurges(listOfNotNull(deletionId))
            deletionId != null
        }
    }

    private suspend fun hideQuote(quoteId: String, undoWindow: Duration): DeleteQuoteResult {
        val deletionId = quoteDeletions.createDeletionId(currentTime.now())
        val zone = currentTime.zone()
        val today = currentTime.today()
        val isHidden = database.withTransaction {
            if (quoteDao.findVisible(quoteId) == null) {
                false
            } else {
                // 숨기기 전에 오늘의 문장을 정해 둔다. 이 문장이 뽑힐 차례였다면 되돌렸을 때 돌아온다.
                pickDailyQuote(today, zone)
                quoteDao.hide(quoteId, deletionId)
                true
            }
        }
        if (!isHidden) return DeleteQuoteResult.NotFound
        if (undoWindow.isFinite()) {
            quoteDeletions.schedulePurge(quoteId, deletionId, undoWindow + PURGE_MARGIN)
        }
        return DeleteQuoteResult.Deleted(deletionId)
    }

    private fun confirmWhenDeleted(quoteId: String, deletion: Deferred<DeleteQuoteResult>) {
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val deleteResult = try {
                deletion.await()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                // 숨기지 못했으니 지울 것도 없다. 실패를 알릴 화면은 이미 없다.
                quoteDeletions.logFailure(exception)
                return@launch
            }
            if (deleteResult is DeleteQuoteResult.Deleted) {
                confirmDelete(quoteId, deleteResult.deletionId)
            }
        }
    }

    // 이미 골라 둔 문장이 보이면 아무것도 쓰지 않는다.
    private suspend fun readDailyQuote(today: LocalDate, zone: ZoneId): QuoteWithBookRow? {
        return dailyPickDao.findVisibleQuote(today.toString())
            ?: database.withTransaction { pickDailyQuote(today, zone) }
    }

    // 트랜잭션 안에서 부른다. 고른 문장이 삭제 대기 중이면 기록은 그대로 두고 완전히 지운 뒤에 고를 문장을
    // 미리 돌려준다. 되돌리면 원래 문장이 돌아온다.
    private suspend fun pickDailyQuote(today: LocalDate, zone: ZoneId): QuoteWithBookRow? {
        val date = today.toString()
        dailyPickDao.findVisibleQuote(date)?.let { pickedQuote -> return pickedQuote }
        val candidate = dailyPickDao.findCandidate(today.startMillis(zone)) ?: return null
        if (!dailyPickDao.exists(date)) {
            dailyPickDao.insertIfAbsent(DailyPickEntity(date, candidate.quote.id))
        }
        return candidate
    }

    // 문장이나 책이 바뀔 때마다 [read]를 다시 부른다. 날짜와 시간대는 [read]에서 읽어야 바뀐 값을 따른다.
    private fun <T> observeRecords(read: suspend () -> T): Flow<T> {
        return database.invalidationTracker
            .createFlow("Quote", "Book")
            .map { read() }
            .distinctUntilChanged()
    }

    private companion object {
        // SQLite가 한 번에 바인드할 수 있는 수보다 넉넉히 작게 나눈다.
        const val MAX_BOUND_IDS = 500
    }
}
