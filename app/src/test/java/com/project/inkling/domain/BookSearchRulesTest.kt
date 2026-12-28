package com.project.inkling.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookSearchRulesTest {
    @Test
    fun isbn_isNormalizedTo13Digits_onlyWhenTheCheckDigitMatches() {
        assertEquals("9788937460449", toIsbn13OrNull("978-89-374-6044-9"))
        assertEquals("9788937460449", toIsbn13OrNull(" 89 374 6044 0 "))
        assertEquals("9780804429573", toIsbn13OrNull("080442957x"))
        listOf("9788937460448", "8937460441", "1984", "데미안", "", "97889374604490").forEach { text ->
            assertNull(text, toIsbn13OrNull(text))
        }
    }

    @Test
    fun results_areOrderedByHowCloselyTheyMatch_keepingReceivedOrder() {
        val results = listOf(
            book("다른 책", "모름"),
            book("헤세 평전", "데 미안"),
            book("베어클래식 데미안"),
            book("데미안 프로젝트"),
            book("데미안", publisher = "가"),
            book("데 미안 ", publisher = "나"),
        )

        assertEquals(
            listOf("데미안", "데 미안 ", "데미안 프로젝트", "베어클래식 데미안", "헤세 평전", "다른 책"),
            arrangeSearchResults(results, "데미안").map { it.title },
        )
    }

    @Test
    fun sameBook_isKeptOnce_byIsbnOrByTitleAuthorAndPublisher() {
        val results = listOf(
            book("데미안", isbn = "9788937460449"),
            book("데미안(표기가 다름)", isbn = "9788937460449"),
            // ISBN이 둘 다 있고 다르면 다른 책이다.
            book("데미안", isbn = "9788932963365"),
            book(" 데미안 "),
            book("페스트"),
            book("페스트"),
            book("페스트", isbn = "9788937462672"),
        )

        assertEquals(
            listOf("9788937460449", "9788932963365", null),
            arrangeSearchResults(results, "없음").map { it.isbn13 },
        )
    }

    @Test
    fun knownBooks_areRemovedOnlyFromTheNewResults() {
        val known = listOf(book("데미안", isbn = "9788937460449"), book("페스트"))
        val added = listOf(book("페스트"), book("변신"), book("새 판", isbn = "9788937460449"))

        assertEquals(listOf("변신"), withoutKnownBooks(added, known).map { it.title })
    }

    private fun book(
        title: String,
        author: String = "저자",
        publisher: String? = null,
        isbn: String? = null,
    ) = BookSearchResult(title, author, publisher = publisher, isbn13 = isbn)
}
