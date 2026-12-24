package com.project.inkling.domain

import java.util.Locale

// 같은 책인지 비교할 때 쓰는 값이다. 원래 제목과 저자는 바꾸지 않는다.
data class BookEdition(
    val title: String,
    val author: String,
    val publisher: String?,
    val isbn13: String?,
)

val Book.edition: BookEdition
    get() = BookEdition(title, author, publisher, isbn13)

val BookSearchResult.edition: BookEdition
    get() = BookEdition(title, author, publisher, isbn13)

// 둘 다 ISBN이 있으면 ISBN만, 아니면 정리한 제목·저자·출판사로 같은 판인지 판정한다.
fun isSameEdition(first: BookEdition, second: BookEdition): Boolean {
    val firstIsbn = first.isbnKey
    val secondIsbn = second.isbnKey
    if (firstIsbn != null && secondIsbn != null) return firstIsbn == secondIsbn
    return first.bibliographicKey == second.bibliographicKey
}

// 앞뒤·연속 공백과 대소문자를 무시하고 제목과 저자가 같은지 판정한다.
fun isSameTitleAndAuthor(book: Book, title: String, author: String): Boolean {
    return book.title.toComparisonKey() == title.toComparisonKey() &&
        book.author.toComparisonKey() == author.toComparisonKey()
}

// 검색 결과의 자리마다 책장에 있는 같은 판의 책 id를 찾는다. 여러 권이면 [shelfBooks]의 앞쪽 책이다.
fun matchShelfBooks(
    searchResults: List<BookSearchResult>,
    shelfBooks: List<Book>,
): Map<Int, String> {
    // 결과마다 책장을 다시 훑지 않도록 한 번만 색인한다.
    val booksByIsbn = shelfBooks.firstBookBy { book -> book.edition.isbnKey }
    val booksByBibliography = shelfBooks.firstBookBy { book -> book.edition.bibliographicKey }
    val booksWithoutIsbn = shelfBooks
        .filter { book -> book.edition.isbnKey == null }
        .firstBookBy { book -> book.edition.bibliographicKey }

    return buildMap {
        searchResults.forEachIndexed { index, searchResult ->
            val edition = searchResult.edition
            val isbn = edition.isbnKey
            val shelfBook = if (isbn == null) {
                booksByBibliography[edition.bibliographicKey]
            } else {
                booksByIsbn[isbn] ?: booksWithoutIsbn[edition.bibliographicKey]
            }
            if (shelfBook != null) put(index, shelfBook.id)
        }
    }
}

private data class BibliographicKey(
    val title: String,
    val author: String,
    val publisher: String,
)

private val BookEdition.bibliographicKey: BibliographicKey
    get() = BibliographicKey(
        title = title.toComparisonKey(),
        author = author.toComparisonKey(),
        publisher = publisher.orEmpty().toComparisonKey(),
    )

private val BookEdition.isbnKey: String?
    get() = isbn13
        ?.filterNot { character -> character == '-' || character.isWhitespace() }
        ?.ifEmpty { null }

private val WHITESPACES = Regex("\\s+")

private fun String.toComparisonKey(): String {
    return trim().replace(WHITESPACES, " ").lowercase(Locale.ROOT)
}

private fun <K : Any> List<Book>.firstBookBy(keyOf: (Book) -> K?): Map<K, Book> {
    val firstBooks = mutableMapOf<K, Book>()
    forEach { book ->
        val key = keyOf(book)
        if (key != null) firstBooks.putIfAbsent(key, book)
    }
    return firstBooks
}
