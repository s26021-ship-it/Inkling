package com.project.inkling.data.repository

import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookWithQuoteCount
import com.project.inkling.domain.Quote
import com.project.inkling.domain.QuoteWithBook
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

// 앱에서는 아직 DB나 DataStore로 옮기지 않은 설정만 여기에 둔다. 책과 문장은 Context가 없는 JVM 테스트에서만 쓴다.
// 책 삭제와 모두 지우기가 중간 상태를 보이지 않도록 모든 기록을 상태 하나에 둔다.
class InMemoryRecordStore(
    initialRecordsProvider: InitialRecordsProvider,
    private val applicationScope: CoroutineScope,
) {
    private val _state = MutableStateFlow(
        initialRecordsProvider.createInitialRecords().toRecordState(),
    )
    private val lastDeletionToken = AtomicLong()
    private val purgeJobs = ConcurrentHashMap<Long, Job>()

    internal val currentState: RecordState
        get() = _state.value

    internal fun <T> observe(select: (RecordState) -> T): Flow<T> {
        return _state.map { recordState -> select(recordState) }.distinctUntilChanged()
    }

    // 다른 갱신과 겹치면 [change]가 다시 불린다. 시각 읽기나 타이머 시작 같은 부수 효과를 넣지 않는다.
    internal fun <T> update(change: (RecordState) -> StateChange<T>): T {
        while (true) {
            val previousState = _state.value
            val stateChange = change(previousState)
            if (_state.compareAndSet(previousState, stateChange.newState)) {
                return stateChange.outcome
            }
        }
    }

    // 같은 문장을 같은 시각에 다시 지워도 구분되도록 시각 대신 번호를 쓴다.
    internal fun createDeletionToken(): Long = lastDeletionToken.incrementAndGet()

    internal fun schedulePurge(quoteId: String, deletionToken: Long, delayDuration: Duration) {
        val purgeJob = applicationScope.launch(start = CoroutineStart.LAZY) {
            delay(delayDuration)
            purgeQuote(quoteId, deletionToken)
        }
        purgeJobs[deletionToken] = purgeJob
        purgeJob.invokeOnCompletion { purgeJobs.remove(deletionToken) }
        purgeJob.start()
    }

    internal fun cancelPurges(deletionTokens: Collection<Long>) {
        deletionTokens.forEach { deletionToken -> purgeJobs.remove(deletionToken)?.cancel() }
    }

    internal fun purgeQuote(quoteId: String, deletionToken: Long) {
        update { recordState ->
            // 그사이 되돌렸거나 다시 지웠다면 이 번호로 지울 문장이 아니다.
            if (recordState.quotes[quoteId]?.deletionToken == deletionToken) {
                recordState.withoutQuotes(setOf(quoteId)) returning Unit
            } else {
                recordState returning Unit
            }
        }
    }
}

internal data class StateChange<out T>(
    val newState: RecordState,
    val outcome: T,
)

internal infix fun <T> RecordState.returning(outcome: T): StateChange<T> {
    return StateChange(this, outcome)
}

internal data class StoredQuote(
    val quote: Quote,
    // 한 번에 저장한 문장은 시각이 같아 순서를 따로 남긴다. DB의 savedOrder에 해당한다.
    val savedOrder: Long,
    // 값이 있으면 삭제 대기 중이다. DB의 deletedAt에 해당한다.
    val deletionToken: Long? = null,
)

internal data class RecordState(
    val books: Map<String, Book> = emptyMap(),
    val quotes: Map<String, StoredQuote> = emptyMap(),
    val dailyPicks: Map<LocalDate, String> = emptyMap(),
    val settings: AppSettings = AppSettings(),
    val nextSavedOrder: Long = 0,
) {
    val visibleQuotes: List<StoredQuote>
        get() = quotes.values.filter { storedQuote -> storedQuote.deletionToken == null }

    fun visibleQuote(quoteId: String): StoredQuote? {
        return quotes[quoteId]?.takeIf { storedQuote -> storedQuote.deletionToken == null }
    }

    fun withQuoteCounts(selectedBooks: List<Book>): List<BookWithQuoteCount> {
        val quoteCounts = visibleQuotes
            .groupingBy { storedQuote -> storedQuote.quote.bookId }
            .eachCount()
        return selectedBooks.map { book -> BookWithQuoteCount(book, quoteCounts[book.id] ?: 0) }
    }

    fun withBook(quote: Quote): QuoteWithBook = QuoteWithBook(quote, books.getValue(quote.bookId))

    fun saveBook(book: Book): RecordState = copy(books = books + (book.id to book))

    fun saveQuote(storedQuote: StoredQuote): RecordState {
        return copy(quotes = quotes + (storedQuote.quote.id to storedQuote))
    }

    // 오늘의 문장 이력도 함께 지워야 다시 고를 수 있다.
    fun withoutQuotes(quoteIds: Set<String>): RecordState {
        return copy(
            quotes = quotes - quoteIds,
            dailyPicks = dailyPicks.filterValues { quoteId -> quoteId !in quoteIds },
        )
    }
}

private fun InitialRecords.toRecordState(): RecordState {
    return RecordState(
        books = books.associateBy(Book::id),
        quotes = quotes
            .mapIndexed { index, quote -> StoredQuote(quote, savedOrder = index.toLong()) }
            .associateBy { storedQuote -> storedQuote.quote.id },
        dailyPicks = dailyPicks.associate { dailyPick -> dailyPick.date to dailyPick.quoteId },
        nextSavedOrder = quotes.size.toLong(),
    )
}
