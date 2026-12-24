package com.project.inkling.widget

import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.DailyQuoteState
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** 문장 위젯에 보이는 것. */
internal sealed interface DailyWidgetContent {
    data class Shown(
        val quoteId: String,
        val text: String,
        val bookTitle: String,
        val author: String,
        val page: Int?,
    ) : DailyWidgetContent

    /** 오늘의 문장이 삭제 대기 중이라 문장을 보이지 않는다. */
    data object Hidden : DailyWidgetContent

    data object Empty : DailyWidgetContent
}

internal fun dailyWidgetContent(state: DailyQuoteState): DailyWidgetContent = when (state) {
    is DailyQuoteState.Shown -> DailyWidgetContent.Shown(
        quoteId = state.quote.quote.id,
        text = state.quote.quote.text,
        bookTitle = state.quote.book.title,
        author = state.quote.book.author,
        page = state.quote.quote.page,
    )

    DailyQuoteState.Hidden -> DailyWidgetContent.Hidden
    DailyQuoteState.None -> DailyWidgetContent.Empty
}

// 앱 화면과 같은 오늘의 문장을 쓴다.
internal fun observeDailyWidgetContent(
    quoteRepository: QuoteRepository,
): Flow<DailyWidgetContent> = quoteRepository.observeDailyQuote().map(::dailyWidgetContent)

// 이번 달은 구독할 때 계산한다.
internal fun observeMonthQuoteCount(
    quoteRepository: QuoteRepository,
    currentTime: CurrentTime,
): Flow<Int> = flow {
    emitAll(quoteRepository.observeQuoteCount(YearMonth.from(currentTime.today())))
}
