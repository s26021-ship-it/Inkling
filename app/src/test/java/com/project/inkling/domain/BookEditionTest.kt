package com.project.inkling.domain

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookEditionTest {
    private val demian = BookEdition("데미안", "헤르만 헤세", "민음사", isbn13 = null)

    @Test
    fun bothIsbns_decideAlone() {
        val withIsbn = demian.copy(isbn13 = "9780000000001")

        assertTrue(isSameEdition(withIsbn, BookEdition("다른 제목", "", null, "978-0-0000-0000-1")))
        assertFalse(isSameEdition(withIsbn, demian.copy(isbn13 = "9780000000002")))
    }

    @Test
    fun missingIsbn_comparesCleanedTitleAuthorAndPublisher() {
        val withIsbn = demian.copy(isbn13 = "9780000000001")

        assertTrue(isSameEdition(withIsbn, demian))
        assertTrue(isSameEdition(withIsbn, demian.copy(isbn13 = " ")))
        assertTrue(isSameEdition(demian, BookEdition(" 데미안 ", "헤르만   헤세", "민음사 ", null)))
        assertTrue(
            isSameEdition(
                BookEdition("Demian", "Hesse", "Penguin", null),
                BookEdition("DEMIAN", "hesse", "PENGUIN", null),
            ),
        )
        assertFalse(isSameEdition(demian, demian.copy(publisher = "문학동네")))
        assertFalse(isSameEdition(demian, demian.copy(publisher = null)))
    }

    @Test
    fun shelfMatches_agreeWithSameEditionForEveryPair() {
        val editions = listOf(
            demian,
            demian.copy(isbn13 = "9780000000001"),
            demian.copy(isbn13 = "9780000000002"),
            demian.copy(publisher = "문학동네"),
            demian.copy(title = "페스트", isbn13 = "9780000000001"),
        )

        for (searched in editions) {
            for (onShelf in editions) {
                val matches = matchShelfBooks(
                    searchResults = listOf(searched.toSearchResult()),
                    shelfBooks = listOf(onShelf.toBook("shelf")),
                )
                val expected = if (isSameEdition(searched, onShelf)) mapOf(0 to "shelf") else emptyMap()
                assertEquals("$searched / $onShelf", expected, matches)
            }
        }
    }

    @Test
    fun shelfMatches_keepResultPositionsAndPreferTheFirstShelfBook() {
        val matches = matchShelfBooks(
            searchResults = listOf(
                demian.copy(title = "페스트").toSearchResult(),
                demian.toSearchResult(),
            ),
            shelfBooks = listOf(demian.toBook("first"), demian.toBook("second")),
        )

        assertEquals(mapOf(1 to "first"), matches)
    }

    private fun BookEdition.toSearchResult() = BookSearchResult(
        title = title,
        author = author,
        publisher = publisher,
        isbn13 = isbn13,
    )

    private fun BookEdition.toBook(id: String) = Book(
        id = id,
        title = title,
        author = author,
        publisher = publisher,
        isbn13 = isbn13,
        source = BookSource.LIBRARY,
        status = ReadingStatus.WANT,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )
}
