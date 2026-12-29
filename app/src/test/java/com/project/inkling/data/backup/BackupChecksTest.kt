package com.project.inkling.data.backup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupChecksTest {
    private val book = sampleBook("b")
    private val quote = sampleQuote("q", bookId = "b")
    private val maxTime = 253_402_300_799_999

    @Test
    fun bookValuesThatCrashTheApp_areRejected() {
        listOf(
            book.copy(source = "library"),
            book.copy(source = ""),
            book.copy(status = "DONE"),
            book.copy(rating = 0),
            book.copy(rating = 11),
            book.copy(startDate = ""),
            book.copy(startDate = "2026-02-30"),
            book.copy(startDate = "2026-1-1"),
            book.copy(endDate = "+10000-01-01"),
            book.copy(endDate = "-0001-01-01"),
            book.copy(endDate = "2026-12-01T00:00"),
            book.copy(endDate = "２０２６-12-01"),
            book.copy(createdAt = -1),
            book.copy(updatedAt = maxTime + 1),
            book.copy(reviewedAt = Long.MAX_VALUE),
        ).forEach { broken -> assertNull("$broken", backupOf(listOf(broken)).checkedOrNull()) }
    }

    @Test
    fun quoteTimesOutOfRange_areRejected() {
        listOf(
            quote.copy(createdAt = -1),
            quote.copy(updatedAt = maxTime + 1),
            quote.copy(thoughtAt = Long.MIN_VALUE),
        ).forEach { broken ->
            assertNull("$broken", backupOf(listOf(book), listOf(broken)).checkedOrNull())
        }
    }

    @Test
    fun boundaryAndHarmlessValues_areKept() {
        val books = listOf(
            book.copy(rating = 1),
            book.copy(rating = 10, startDate = "0000-01-01", endDate = "9999-12-31"),
            book.copy(createdAt = 0, updatedAt = maxTime, reviewedAt = 0),
            book.copy(title = "", author = "", review = "", isbn13 = "x"),
            book.copy(pageCount = -1, publishYear = 0),
            book.copy(startDate = "2026-12-20", endDate = "2026-12-01"),
            book.copy(status = "STOPPED", source = "MANUAL"),
        ).mapIndexed { index, allowed -> allowed.copy(id = "b$index") }
        val quotes = listOf(
            quote.copy(id = "zero", bookId = "b0", page = 0),
            quote.copy(id = "blank", bookId = "b0", text = "", thought = "", page = -5),
        )
        val file = backupOf(books, quotes)

        assertEquals(file, file.checkedOrNull())
    }

    @Test
    fun ids_mustBeFilledShortAndUnique() {
        val longId = "가".repeat(200)
        assertNotNull(backupOf(listOf(book.copy(id = longId))).checkedOrNull())

        listOf(
            backupOf(listOf(book.copy(id = ""))),
            backupOf(listOf(book.copy(id = " "))),
            backupOf(listOf(book.copy(id = longId + "가"))),
            backupOf(listOf(book), listOf(quote.copy(id = ""))),
            backupOf(listOf(book), listOf(quote.copy(id = longId + "가"))),
            backupOf(listOf(book, book.copy(title = "다른 제목"))),
            backupOf(listOf(book), listOf(quote, quote.copy(text = "다른 문장"))),
        ).forEach { broken -> assertNull("$broken", broken.checkedOrNull()) }
    }

    @Test
    fun brokenReferencesAndDailyPicks_areRejected() {
        val pick = BackupDailyPick("2026-12-23", "q")
        assertNotNull(backupOf(listOf(book), listOf(quote), listOf(pick)).checkedOrNull())

        assertNull(backupOf(quotes = listOf(quote)).checkedOrNull())
        assertNull(backupOf(listOf(book), dailyPicks = listOf(pick)).checkedOrNull())
        listOf(
            listOf(pick, pick),
            listOf(pick.copy(date = "2026-13-01")),
        ).forEach { picks ->
            assertNull(backupOf(listOf(book), listOf(quote), picks).checkedOrNull())
        }
    }

    @Test
    fun titleAuthorAndPublisher_areEachLimitedTo1000Characters() {
        val longest = "\n".repeat(1_000)

        assertNotNull(checkedWith(book.copy(title = longest, author = longest, publisher = longest)))
        assertNull(checkedWith(book.copy(title = longest + "\n")))
        assertNull(checkedWith(book.copy(author = longest + "\n")))
        assertNull(checkedWith(book.copy(publisher = longest + "\n")))
    }

    @Test
    fun textAndThought_areLimitedTo50000CharactersTogether() {
        val longest = "\n".repeat(50_000)
        val half = "\n".repeat(25_000)

        assertNotNull(checkedWith(quote.copy(text = longest, thought = null)))
        assertNotNull(checkedWith(quote.copy(text = half, thought = half)))
        assertNull(checkedWith(quote.copy(text = longest + "\n", thought = null)))
        assertNull(checkedWith(quote.copy(text = half, thought = half + "\n")))
    }

    @Test
    fun isbnAndDescription_areLimitedTo2100CharactersTogether() {
        val longest = book.copy(isbn13 = "가".repeat(100), description = "가".repeat(2_000))

        assertNotNull(checkedWith(longest))
        assertNull(checkedWith(longest.copy(isbn13 = longest.isbn13 + "가")))
        assertNull(checkedWith(longest.copy(description = longest.description + "가")))
    }

    @Test
    fun lineBreaksInBookInfo_becomeSpaces() {
        val lines = "가\n나\r다\u000B라\u000C마\u0085바\u2028사\u2029아"
        val spaced = "가 나 다 라 마 바 사 아"
        val original = book.copy(
            title = lines,
            author = lines,
            publisher = lines,
            isbn13 = lines,
            description = lines,
            review = lines,
        )

        val checked = checkedWith(original)!!.books.single()

        assertEquals(
            original.copy(publisher = spaced, isbn13 = spaced, description = spaced),
            checked,
        )
    }

    @Test
    fun longestBookFromSearch_canBeExportedAndImported() {
        val original = book.copy(
            publisher = "가나\n출판사",
            isbn13 = "9788937460449",
            description = "가".repeat(2_000),
        )
        val expected = backupOf(listOf(original.copy(publisher = "가나 출판사")))

        val exported = checkedWith(original)!!

        assertEquals(expected, exported)
        assertEquals(
            DecodedBackup.Valid(expected),
            BackupCodec.decode(BackupCodec.encode(exported)),
        )
    }

    @Test
    fun review_isLimitedTo50000CharactersOnItsOwn() {
        val longest = "\n".repeat(50_000)

        assertNotNull(checkedWith(book.copy(review = longest)))
        assertNull(checkedWith(book.copy(review = longest + "\n")))
    }

    @Test
    fun storedBytes_countsWhatSqliteStores() {
        assertEquals(1L, storedBytes("a", null))
        assertEquals(2L, storedBytes("é"))
        assertEquals(6L, storedBytes("가", "나"))
        assertEquals(4L, storedBytes("😀"))
        // 짝이 없는 서로게이트도 저장하면 3바이트다.
        assertEquals(4L, storedBytes("\uD800a"))
        assertEquals(3L, storedBytes("\uDC00"))
    }

    @Test
    fun recordCounts_areLimited() {
        val books = List(10_001) { index -> sampleBook("$index") }
        val quotes = List(50_001) { index -> sampleQuote("$index", "0") }
        val picks = List(40_001) { index -> BackupDailyPick("$index", "0") }

        assertFalse(
            backupOf(books.drop(1), quotes.drop(1), picks.drop(1)).hasTooManyRecords(),
        )
        assertTrue(backupOf(books = books).hasTooManyRecords())
        assertTrue(backupOf(quotes = quotes).hasTooManyRecords())
        assertTrue(backupOf(dailyPicks = picks).hasTooManyRecords())
    }

    @Test
    fun dailyPicksAfterTomorrow_areDropped() {
        val picks = listOf("2020-01-01", "2026-12-31", "2027-01-01", "2027-01-02", "9999-12-31")
            .map { date -> BackupDailyPick(date, "q") }

        assertEquals(picks.take(3), picks.withoutFuture(LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun coverUrl_isCleanedOrDropped() {
        val longest = "https://example.com/" + "a".repeat(2_028)
        mapOf(
            longest to longest,
            longest + "a" to null,
            // 정리하면 한 글자가 %EA%B0%80로 길어진다.
            "https://example.com/" + "가".repeat(1_000) to null,
            "https://user:pass@example.com/a" to null,
            "https://user@example.com/a" to null,
            "https://:pass@example.com/a" to null,
            " HTTPS://Example.COM:443/a/../b c " to "https://example.com/b%20c",
            "x".repeat(3_000_000) to null,
        ).forEach { (coverUrl, expected) ->
            val checked = backupOf(listOf(book.copy(coverUrl = coverUrl))).checkedOrNull()
            assertEquals(expected, checked!!.books.single().coverUrl)
        }
    }

    @Test
    fun brokenCoverValues_becomeNull() {
        val books = listOf(
            book.copy(id = "1", coverUrl = "file:///data/x", coverColor = "red"),
            book.copy(id = "2", coverUrl = "content://a/b", coverColor = "#12345"),
            book.copy(id = "3", coverUrl = "HTTP://example.com/a", coverColor = "#abcdef"),
        )

        val checked = backupOf(books).checkedOrNull()!!.books

        assertEquals(listOf(null, null, "http://example.com/a"), checked.map { it.coverUrl })
        assertEquals(listOf(null, null, "#abcdef"), checked.map { it.coverColor })
    }

    private fun checkedWith(book: BackupBook) = backupOf(listOf(book)).checkedOrNull()

    private fun checkedWith(quote: BackupQuote) =
        backupOf(listOf(book), listOf(quote)).checkedOrNull()

    @Test
    fun kakaoCoverUrl_survivesTheBackupRoundTrip() {
        val thumbnail = "https://search1.kakaocdn.net/thumb/R120x174.q85/?fname=http%3A%2F%2Ft1%2Fa"

        val checked = backupOf(listOf(sampleBook("kakao").copy(coverUrl = thumbnail)))
            .checkedOrNull()

        assertEquals(thumbnail, checked!!.books.single().coverUrl)
    }
}
