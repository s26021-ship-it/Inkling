package com.project.inkling.ui.quote.list

import com.project.inkling.domain.QuoteSort
import com.project.inkling.domain.QuoteWithBook
import java.time.YearMonth
import java.time.ZoneId

internal const val COLLAPSED_QUOTE_COUNT = 3

// 저장소가 정렬해 준 순서를 그대로 두고 달이나 책으로 묶는다.
internal fun groupQuotes(
    quotes: List<QuoteWithBook>,
    sort: QuoteSort,
    zone: ZoneId,
    expandedKeys: Set<String>,
    isSearching: Boolean,
): List<QuoteGroup> {
    return quotes
        .groupBy { (quote, book) ->
            when (sort) {
                QuoteSort.LATEST -> "month-${YearMonth.from(quote.createdAt.atZone(zone))}"
                QuoteSort.BOOK -> "book-${book.id}"
            }
        }
        .map { (key, groupedQuotes) ->
            val (firstQuote, firstBook) = groupedQuotes.first()
            val shownQuotes = if (isSearching || key in expandedKeys) {
                groupedQuotes
            } else {
                groupedQuotes.take(COLLAPSED_QUOTE_COUNT)
            }
            QuoteGroup(
                key = key,
                title = when (sort) {
                    QuoteSort.LATEST ->
                        QuoteGroupTitle.Month(YearMonth.from(firstQuote.createdAt.atZone(zone)))

                    QuoteSort.BOOK -> QuoteGroupTitle.Book(firstBook.title)
                },
                totalCount = groupedQuotes.size,
                quotes = shownQuotes.map { it.toListItem() },
                hiddenCount = groupedQuotes.size - shownQuotes.size,
            )
        }
}

private fun QuoteWithBook.toListItem() = QuoteListItem(
    id = quote.id,
    text = quote.text,
    bookTitle = book.title,
    author = book.author,
    page = quote.page,
)
