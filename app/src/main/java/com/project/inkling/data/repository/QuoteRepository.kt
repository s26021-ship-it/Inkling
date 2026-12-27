package com.project.inkling.data.repository

import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.NewQuote
import com.project.inkling.domain.Quote
import com.project.inkling.domain.QuoteSort
import com.project.inkling.domain.QuoteWithBook
import java.time.YearMonth
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow

interface QuoteRepository {
    // 문장, 생각, 책 제목, 저자에 검색어가 들어 있는 문장을 관찰한다.
    fun observeQuotes(
        query: String = "",
        sort: QuoteSort = QuoteSort.LATEST,
    ): Flow<List<QuoteWithBook>>

    // observeQuotes와 같은 문장을 달이나 책으로 묶어, 앞에서부터 정한 수까지만 관찰한다.
    fun observeQuoteGroups(request: QuoteGroupRequest): Flow<LoadedQuoteGroups>

    // 책 한 권에 모은 문장을 관찰한다.
    fun observeBookQuotes(
        bookId: String,
        sort: BookQuoteSort = BookQuoteSort.PAGE,
    ): Flow<List<Quote>>

    // 가장 최근에 모은 문장을 [limit]개까지 관찰한다.
    fun observeRecentQuotes(limit: Int): Flow<List<QuoteWithBook>>

    // 문장 하나를 관찰하고, 없거나 삭제 대기 중이면 null을 보낸다.
    fun observeQuote(quoteId: String): Flow<QuoteWithBook?>

    // 모은 문장의 전체 수를 관찰한다.
    fun observeQuoteCount(): Flow<Int>

    // 기기 시간대로 그달에 모은 문장의 수를 관찰한다.
    fun observeQuoteCount(month: YearMonth): Flow<Int>

    // 오늘의 문장을 관찰하고, 아직 고르지 않았으면 골라서 기록한다.
    // 날짜는 구독할 때와 기록이 바뀔 때만 다시 확인하므로 화면을 켜 둔 채 자정이 지나면 바로 바뀌지 않는다.
    fun observeDailyQuote(): Flow<DailyQuoteState>

    // "다른 문장"으로 보여 줄 다음 문장을 찾는다. 오늘의 문장 기록은 바꾸지 않고, 넘길 문장이 없으면 null이다.
    suspend fun nextQuote(currentQuoteId: String): QuoteWithBook?

    // 여러 문장을 한 번에 저장한다. 책이 없으면 하나도 저장하지 않는다.
    suspend fun addQuotes(bookId: String, newQuotes: List<NewQuote>): AddQuotesResult

    // 문장과 책, 쪽수, 생각을 고친다. 옮길 책이 없으면 아무것도 고치지 않는다.
    suspend fun updateQuote(
        quoteId: String,
        bookId: String,
        text: String,
        page: Int?,
        thought: String?,
    ): UpdateQuoteResult

    // 생각만 고친다. 비우면 생각을 지운다.
    suspend fun updateThought(quoteId: String, thought: String?): UpdateResult

    // 문장을 바로 숨기고 되돌릴 시간이 지나면 완전히 지운다. 화면을 떠나도 계속된다.
    // [undoWindow]가 Duration.INFINITE이면 confirmDelete를 부를 때까지 기다린다.
    // 이미 삭제 대기 중이면 NotFound이며 화면은 무시한다.
    suspend fun deleteQuote(
        quoteId: String,
        undoWindow: Duration = DEFAULT_UNDO_WINDOW,
    ): DeleteQuoteResult

    // 삭제 대기를 끝내고 완전히 지운다.
    // 화면은 부르지 않는다. 모든 문장 삭제의 되돌리기를 맡는 DeletedQuoteViewModel이,
    // 토스트가 되돌리기 없이 닫히거나 다음 삭제를 하거나 앱 화면이 사라질 때 부른다.
    // 화면 scope가 취소된 뒤(onCleared)에도 처리되어야 하므로 suspend가 아니다.
    // [deletionId]의 삭제를 이미 되돌렸거나 다시 지웠으면 아무 일도 하지 않는다.
    fun confirmDelete(quoteId: String, deletionId: Long)

    // 삭제 대기 중인 문장을 되살리고, 이미 완전히 지워졌으면 false를 돌려준다.
    suspend fun restoreQuote(quoteId: String): Boolean

    companion object {
        val DEFAULT_UNDO_WINDOW: Duration = 5.seconds
    }
}
