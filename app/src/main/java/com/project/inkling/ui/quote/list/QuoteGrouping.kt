package com.project.inkling.ui.quote.list

import com.project.inkling.data.repository.LoadedQuoteGroup
import com.project.inkling.data.repository.QuoteGroupHeading
import com.project.inkling.domain.QuoteWithBook

internal const val COLLAPSED_QUOTE_COUNT = 3

internal fun LoadedQuoteGroup.toQuoteGroup(): QuoteGroup {
    return QuoteGroup(
        key = key,
        title = when (val loadedHeading = heading) {
            is QuoteGroupHeading.Month -> QuoteGroupTitle.Month(loadedHeading.month)
            is QuoteGroupHeading.Book -> QuoteGroupTitle.Book(loadedHeading.title)
        },
        totalCount = totalCount,
        quotes = quotes.map { it.toListItem() },
        hiddenCount = totalCount - openCount,
        hasMore = quotes.size < openCount,
    )
}

private fun QuoteWithBook.toListItem() = QuoteListItem(
    id = quote.id,
    text = quote.text,
    bookTitle = book.title,
    author = book.author,
    page = quote.page,
)
