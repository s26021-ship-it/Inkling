package com.project.inkling.data.repository

import com.project.inkling.domain.Book
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.BookSort

internal val RECENTLY_ADDED_BOOKS: Comparator<Book> =
    compareByDescending<Book> { book -> book.createdAt }
        .thenBy { book -> book.id }

private val TITLE_ORDER: Comparator<Book> =
    compareBy(String.CASE_INSENSITIVE_ORDER) { book: Book -> book.title }
        .then(RECENTLY_ADDED_BOOKS)

internal fun BookSort.toComparator(): Comparator<Book> {
    return when (this) {
        BookSort.RECENTLY_ADDED -> RECENTLY_ADDED_BOOKS

        BookSort.RATING_HIGH ->
            compareBy<Book, Int?>(nullsLast(reverseOrder())) { book -> book.rating }
                .then(RECENTLY_ADDED_BOOKS)

        BookSort.RATING_LOW ->
            compareBy<Book, Int?>(nullsLast(naturalOrder())) { book -> book.rating }
                .then(RECENTLY_ADDED_BOOKS)

        BookSort.TITLE -> TITLE_ORDER
    }
}

internal val LATEST_QUOTES: Comparator<StoredQuote> =
    compareByDescending<StoredQuote> { storedQuote -> storedQuote.quote.createdAt }
        .thenBy { storedQuote -> storedQuote.savedOrder }

internal val QUOTES_BY_PAGE: Comparator<StoredQuote> =
    compareBy<StoredQuote, Int?>(nullsLast(naturalOrder())) { storedQuote ->
        storedQuote.quote.page
    }
        .thenBy { storedQuote -> storedQuote.quote.createdAt }
        .thenBy { storedQuote -> storedQuote.savedOrder }

internal fun BookQuoteSort.toComparator(): Comparator<StoredQuote> {
    return when (this) {
        BookQuoteSort.PAGE -> QUOTES_BY_PAGE
        BookQuoteSort.LATEST -> LATEST_QUOTES
    }
}

// 제목이 같은 다른 책의 문장이 섞이지 않도록 책 순서를 먼저 정한다.
internal fun quotesByBook(books: Map<String, Book>): Comparator<StoredQuote> {
    return compareBy(TITLE_ORDER) { storedQuote: StoredQuote ->
        books.getValue(storedQuote.quote.bookId)
    }.then(QUOTES_BY_PAGE)
}
