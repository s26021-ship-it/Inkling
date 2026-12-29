package com.project.inkling.data.cover

import com.project.inkling.data.search.LibraryResponse
import com.project.inkling.data.search.LibraryBookSearchRepository
import com.project.inkling.data.search.LibraryPage
import com.project.inkling.data.search.LibraryAnswer
import com.project.inkling.data.search.FakeSearchPageDao
import com.project.inkling.data.search.SearchCache
import com.project.inkling.data.search.parseLibraryResponse
import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.domain.BookSearchResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okio.Buffer
import okio.ByteString.Companion.toByteString
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 도서관이 표지 대신 주는 기본 이미지. 로고 파일은 저장소에 두지 않고 같은 크기의 바이트로 시험한다. */
class PlaceholderCoverTest {
    @get:Rule
    val serverRule = MockWebServerRule()

    private val server get() = serverRule.server
    private val placeholderBytes = ByteArray(300) { 1 }
    private val sameSizeCover = ByteArray(300) { 2 }
    private val client = OkHttpClient.Builder()
        .addInterceptor(
            CoverGuard(
                isAllowed = { true },
                placeholder = PlaceholderImage(
                    size = 300,
                    sha256 = placeholderBytes.toByteString().sha256().hex(),
                ),
            ),
        )
        .build()

    private fun answer(bytes: ByteArray) =
        server.enqueue(MockResponse.Builder().body(Buffer().write(bytes)).build())

    private fun TestScope.check() =
        LibraryCoverCheck(client, backgroundScope, toAllowedUrl = { it.toHttpUrlOrNull() })

    private fun url(path: String) = server.url(path).toString()

    @Test
    fun libraryPlaceholder_isKnownByItsSizeAndFullHash() {
        assertEquals(2625L, LIBRARY_PLACEHOLDER.size)
        assertEquals(
            "c061ec0076267e1775f26fdd4b3b7f5f500bdca647a74dc5564be23a4a1497dc",
            LIBRARY_PLACEHOLDER.sha256,
        )
    }

    @Test
    fun placeholder_isNeverReceived_butACoverOfTheSameSizeIs() = runTest {
        val source = LibraryCoverSource(client, toAllowedUrl = { it.toHttpUrlOrNull() })
        answer(placeholderBytes)
        server.enqueue(
            MockResponse.Builder().chunkedBody(Buffer().write(placeholderBytes), 64).build(),
        )
        answer(sameSizeCover)

        assertNull(source.fetch(url("/a.jpg")))
        assertNull(source.fetch(url("/b.jpg")))
        assertArrayEquals(sameSizeCover, source.fetch(url("/c.jpg")))
    }

    @Test
    fun check_remembersAVerdict_butNotAFailure() = runTest {
        val check = check()
        server.enqueue(MockResponse.Builder().code(500).build())
        answer(placeholderBytes)
        answer(sameSizeCover)

        assertFalse(check.isPlaceholder(url("/a.jpg")))
        assertFalse(check.isKnownPlaceholder(url("/a.jpg")))
        repeat(2) { assertTrue(check.isPlaceholder(url("/a.jpg"))) }
        repeat(2) { assertFalse(check.isPlaceholder(url("/b.jpg"))) }

        assertTrue(check.isKnownPlaceholder(url("/a.jpg")))
        assertEquals(3, server.requestCount)
    }

    @Test
    fun otherAddresses_areNotRequested() = runTest {
        val check = LibraryCoverCheck(client, backgroundScope)

        assertFalse(check.isPlaceholder("https://search1.kakaocdn.net/a"))
        assertEquals(0, server.requestCount)
    }

    // 2026-12-29에 받은 응답 그대로다.
    private val libraryResponse = """{"TOTAL_COUNT":"1","PAGE_NO":"1","docs":[{"PUBLISHER":"열린책들","DDC":"823.912","UPDATE_DATE":"20170418","BOOK_TB_CNT":"","BOOK_SUMMARY":"","EA_ADD_CODE":"03840","PUBLISHER_URL":"","AUTHOR":"조지 오웰","SERIES_TITLE":"","KDC":"843.5","EDITION_STMT":"","BOOK_TB_CNT_URL":"https://www.nl.go.kr/seoji/fu/ecip/dbfiles/CIP_FILES_TBL/6159394_6.txt","SET_ISBN":"","REAL_PUBLISH_DATE":"","TITLE_URL":"http://www.nl.go.kr/seoji/fu/ecip/dbfiles/CIP_FILES_TBL/6159394_3.jpg","PRE_PRICE":"14800","BOOK_INTRODUCTION_URL":"","DEPOSIT_YN":"Y","BOOK_SIZE":"","BOOK_SUMMARY_URL":"","EBOOK_YN":"N","REAL_PRICE":"","FORM":"","FORM_DETAIL":"","PAGE":"약 600페이지","CONTROL_NO":"CIP2017006112","SERIES_NO":"","EA_ISBN":"9788932918266","INPUT_DATE":"20170307","BOOK_INTRODUCTION":"","SET_EXPRESSION":"","VOL":"","CIP_YN":"Y","SUBJECT":"8","BIB_YN":"Y","TITLE":"1984년/동물 농장","PUBLISH_PREDATE":"20170330","RELATED_ISBN":"","SET_ADD_CODE":""}]}"""

    private fun TestScope.repository(
        proxied: MutableList<BookSearchResult>,
        isPlaceholder: Boolean,
    ) = LibraryBookSearchRepository(
        librarySource = { _, _, _ -> LibraryAnswer.Found(LibraryPage(emptyList(), true)) },
        searchCache = SearchCache(FakeSearchPageDao(), FakeCurrentTime(), { true }, {}),
        applicationScope = backgroundScope,
        coverSupplements = CoverSupplements(
            coverProxy = { book ->
                proxied += book
                CoverSupplement("https://search1.kakaocdn.net/a", null)
            },
            applicationScope = backgroundScope,
            currentTime = FakeCurrentTime(),
        ),
        coverCheck = LibraryCoverCheck(
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    if (isPlaceholder) throw PlaceholderCoverException()
                    okhttp3.Response.Builder()
                        .request(chain.request())
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(okhttp3.ResponseBody.EMPTY)
                        .build()
                }
                .build(),
            backgroundScope,
        ),
    )

    private fun parsedBook() =
        (parseLibraryResponse(libraryResponse) as LibraryResponse.Books).books.single()

    @Test
    fun bookWithThePlaceholder_isSupplementedLikeABookWithoutACover() = runTest {
        val proxied = mutableListOf<BookSearchResult>()
        val book = parsedBook()
        assertEquals("9788932918266", book.isbn13)
        assertEquals(
            "https://www.nl.go.kr/seoji/fu/ecip/dbfiles/CIP_FILES_TBL/6159394_3.jpg",
            book.coverUrl,
        )

        val supplemented = repository(proxied, isPlaceholder = true).supplement(book)

        assertEquals("https://search1.kakaocdn.net/a", supplemented.coverUrl)
        assertNull(proxied.single().coverUrl)
    }

    @Test
    fun genuineLibraryCover_isKept_withoutAskingTheProxy() = runTest {
        val proxied = mutableListOf<BookSearchResult>()
        val book = parsedBook()

        assertEquals(book, repository(proxied, isPlaceholder = false).supplement(book))
        assertEquals(emptyList<BookSearchResult>(), proxied)
    }
}
