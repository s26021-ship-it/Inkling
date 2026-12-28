package com.project.inkling.domain

import java.util.Locale

// 하이픈과 공백을 뺀 값이 ISBN이면 13자리로 맞추고, 자릿수나 검사 숫자가 다르면 null을 돌려준다.
fun toIsbn13OrNull(text: String): String? {
    val digits = text.filterNot { character -> character == '-' || character.isWhitespace() }
    return when (digits.length) {
        ISBN13_LENGTH -> digits.takeIf { isbn ->
            isbn.all(::isAsciiDigit) && isbn13CheckDigit(isbn.dropLast(1)) == isbn.last()
        }

        ISBN10_LENGTH -> {
            val body = digits.dropLast(1)
            if (body.all(::isAsciiDigit) && isbn10CheckDigit(body) == digits.last().uppercaseChar()) {
                val isbn13Body = ISBN10_PREFIX + body
                isbn13Body + isbn13CheckDigit(isbn13Body)
            } else {
                null
            }
        }

        else -> null
    }
}

// 한 번에 받은 결과에서 같은 책을 하나로 줄이고 검색어에 가까운 순서로 놓는다.
fun arrangeSearchResults(
    results: List<BookSearchResult>,
    query: String,
): List<BookSearchResult> {
    val queryKey = query.toMatchKey()
    // 같은 순위에서는 받은 순서를 지킨다.
    return withoutKnownBooks(results, known = emptyList())
        .sortedBy { result -> result.rankFor(queryKey) }
}

// 이미 보이는 줄의 자리가 바뀌지 않도록 새로 받은 결과에서만 겹치는 책을 뺀다.
fun withoutKnownBooks(
    results: List<BookSearchResult>,
    known: List<BookSearchResult>,
): List<BookSearchResult> {
    val seenBooks = SeenBooks()
    known.forEach(seenBooks::add)
    return results.filter(seenBooks::add)
}

/** 둘 다 ISBN이 있으면 ISBN만, 아니면 정리한 제목·저자·출판사로 비교한다. */
private class SeenBooks {
    private val isbns = mutableSetOf<String>()
    private val allTexts = mutableSetOf<List<String>>()
    private val textsWithoutIsbn = mutableSetOf<List<String>>()

    // 처음 보는 책이면 기억하고 true를 돌려준다.
    fun add(result: BookSearchResult): Boolean {
        val isbn = result.isbn13
        val texts = listOf(result.title, result.author, result.publisher.orEmpty())
            .map { text -> text.toMatchKey() }
        val isKnown = if (isbn == null) {
            texts in allTexts
        } else {
            isbn in isbns || texts in textsWithoutIsbn
        }
        if (isKnown) return false

        allTexts += texts
        if (isbn == null) textsWithoutIsbn += texts else isbns += isbn
        return true
    }
}

private fun BookSearchResult.rankFor(queryKey: String): Int {
    val titleKey = title.toMatchKey()
    return when {
        titleKey == queryKey -> 0
        titleKey.startsWith(queryKey) -> 1
        queryKey in titleKey -> 2
        queryKey in author.toMatchKey() -> 3
        else -> 4
    }
}

// "어린왕자"로 찾아도 "어린 왕자"와 같게 본다.
private fun String.toMatchKey(): String =
    filterNot(Char::isWhitespace).lowercase(Locale.ROOT)

private fun isAsciiDigit(character: Char): Boolean = character in '0'..'9'

private fun isbn13CheckDigit(body: String): Char {
    val sum = body.mapIndexed { index, digit -> (digit - '0') * if (index % 2 == 0) 1 else 3 }.sum()
    return '0' + (10 - sum % 10) % 10
}

private fun isbn10CheckDigit(body: String): Char {
    val sum = body.mapIndexed { index, digit -> (digit - '0') * (ISBN10_LENGTH - index) }.sum()
    val check = (11 - sum % 11) % 11
    return if (check == 10) 'X' else '0' + check
}

private const val ISBN13_LENGTH = 13
private const val ISBN10_LENGTH = 10
private const val ISBN10_PREFIX = "978"
