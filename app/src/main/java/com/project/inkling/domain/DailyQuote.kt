package com.project.inkling.domain

import java.time.LocalDate
import java.time.ZoneId

data class DailyPick(
    val date: LocalDate,
    val quoteId: String,
)

sealed interface DailyQuoteState {
    data class Shown(
        val date: LocalDate,
        val quote: QuoteWithBook,
    ) : DailyQuoteState

    // 오늘 고른 문장이 삭제 대기 중이다. 되돌리면 같은 문장이 다시 보인다.
    data object Hidden : DailyQuoteState

    data object None : DailyQuoteState
}

// 오늘 보여 줄 문장을 고른다.
fun pickDailyQuote(
    quotes: Collection<Quote>,
    pastPicks: Collection<DailyPick>,
    today: LocalDate,
    zone: ZoneId,
): Quote? {
    val quotesBeforeToday = quotes.filter { quote ->
        quote.createdAt.atZone(zone).toLocalDate().isBefore(today)
    }
    val lastShownDates = pastPicks
        .groupBy(DailyPick::quoteId, DailyPick::date)
        .mapValues { (_, shownDates) -> shownDates.max() }

    // 날짜가 null인 문장, 곧 보여 준 적 없는 문장이 맨 앞에 온다.
    return quotesBeforeToday.ifEmpty { quotes }.minWithOrNull(
        compareBy<Quote, LocalDate?>(nullsFirst()) { quote -> lastShownDates[quote.id] }
            .then(QUOTE_CYCLE_ORDER),
    )
}

// "다른 문장"으로 넘길 다음 문장을 고르고, 끝이면 처음으로 돌아간다.
fun nextQuoteAfter(currentQuote: Quote, quotes: Collection<Quote>): Quote? {
    val orderedQuotes = quotes.sortedWith(QUOTE_CYCLE_ORDER)
    val nextQuote = orderedQuotes.firstOrNull { quote ->
        QUOTE_CYCLE_ORDER.compare(quote, currentQuote) > 0
    }
    return (nextQuote ?: orderedQuotes.firstOrNull())
        ?.takeUnless { quote -> quote.id == currentQuote.id }
}

private val QUOTE_CYCLE_ORDER: Comparator<Quote> =
    compareBy(Quote::createdAt, Quote::id)
