package com.project.inkling.data.search

import com.project.inkling.domain.BookSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryResponseTest {
    private fun books(body: String) = parseLibraryResponse(body) as LibraryResponse.Books

    private fun singleBook(vararg fields: Pair<String, String>): BookSearchResult {
        val json = (mapOf("TITLE" to "제목") + fields).entries
            .joinToString { (name, value) -> "\"$name\": \"$value\"" }
        return books("""{"TOTAL_COUNT":"1","docs":[{$json}]}""").books.single()
    }

    @Test
    fun isbnSample_isReadAsOneBook() {
        val response = books(librarySample("isbn13"))

        assertEquals(1, response.totalCount)
        assertEquals(
            BookSearchResult(
                title = "데미안",
                author = "헤르만 헤세",
                publisher = "(주)민음사",
                isbn13 = "9788937460449",
            ),
            response.books.single(),
        )
    }

    @Test
    fun everyBookOfTheSamples_isRead() {
        listOf("title-page1", "title-page2", "author").forEach { name ->
            val response = books(librarySample(name))
            assertEquals(name, 10, response.books.size)
            assertEquals(name, 10, response.receivedCount)
            response.books.forEach { book ->
                assertTrue(book.title, book.title.isNotBlank() && book.title == book.title.trim())
                assertTrue(book.author, book.author.none { it == ';' || it == ':' })
                assertTrue(book.isbn13 == null || book.isbn13!!.length == 13)
                assertTrue(book.coverUrl == null || book.coverUrl!!.startsWith("https://"))
            }
        }
        val firstPage = books(librarySample("title-page1"))
        // 10자리로 온 ISBN도 13자리로 맞춘다.
        assertEquals("9788931911114", firstPage.books.first().isbn13)
        assertEquals(1995, firstPage.books.first().publishYear)
        assertEquals("데미안 신드롬 vol02", firstPage.books[7].title)
        assertEquals(217, firstPage.books[1].pageCount)
    }

    @Test
    fun emptyAndErrorSamples() {
        assertEquals(LibraryResponse.Books(emptyList(), 0, 0), books(librarySample("no-result")))
        listOf("010", "011", "012").forEach { code ->
            assertEquals(LibraryResponse.Error(code), parseLibraryResponse(librarySample("error-$code")))
        }
        assertEquals(
            LibraryResponse.Error(""),
            parseLibraryResponse("""{"RESULT":"ERROR","ERR_CODE":"긴 글이 섞인 코드"}"""),
        )
    }

    @Test
    fun brokenBook_doesNotHideTheOthers() {
        val response = books(
            """
            {"TOTAL_COUNT":"많음","docs":[
                null, 3, "글", {}, {"TITLE":" "}, {"TITLE":["배열"]},
                {"TITLE":"남는 책","PAGE":{"x":1},"AUTHOR":null,"EA_ISBN":"잘못","PUBLISH_PREDATE":7}
            ]}
            """,
        )

        assertEquals(listOf(BookSearchResult("남는 책", author = "")), response.books)
        assertEquals(7, response.receivedCount)
        assertNull(response.totalCount)
    }

    @Test
    fun malformedBodies_areNotExceptions() {
        listOf("", "<html>", "[]", "{}", "null", """{"docs":{}}""", """{"docs":[""").forEach { body ->
            assertEquals(body, LibraryResponse.Malformed, parseLibraryResponse(body))
        }
    }

    @Test
    fun pageCount_isReadOnlyWhenItIsClear() {
        val expected = mapOf(
            "232" to 232,
            "217 p." to 217,
            "[28] p." to 28,
            "0" to null,
            "1" to null,
            "CD" to null,
            "약 290페이지 내외" to null,
            "250, 아이폰5S에서 10pt 기준" to null,
        )
        expected.forEach { (text, count) ->
            assertEquals(text, count, singleBook("PAGE" to text).pageCount)
        }
    }

    @Test
    fun volume_isAddedUnlessTheTitleAlreadyEndsWithIt() {
        val expected = mapOf(
            ("해리 포터" to "1") to "해리 포터 1",
            ("해리 포터 1" to "1") to "해리 포터 1",
            ("해리 포터 11" to "1") to "해리 포터 11 1",
            ("해리 포터 11" to "11") to "해리 포터 11",
            ("데미안 vol02" to "02") to "데미안 vol02",
        )
        expected.forEach { (received, title) ->
            val (receivedTitle, volume) = received
            assertEquals(title, singleBook("TITLE" to receivedTitle, "VOL" to volume).title)
        }
    }

    @Test
    fun longTexts_areCutWithoutBreakingACharacter() {
        val description = singleBook("BOOK_INTRODUCTION" to "가".repeat(1_999) + "😀").description!!

        assertEquals("가".repeat(1_999), description)
        assertEquals(300, singleBook("TITLE" to "가".repeat(5_000)).title.length)
    }

    @Test
    fun coverOutsideTheLibrary_isIgnored() {
        assertNull(singleBook("TITLE_URL" to "https://example.com/a.jpg").coverUrl)
        assertEquals(
            "https://www.nl.go.kr/a.JPG",
            singleBook("TITLE_URL" to "http://www.nl.go.kr/a.JPG").coverUrl,
        )
    }
}
