package com.project.inkling.data.search

import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchField
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.SocketEffect
import mockwebserver3.junit4.MockWebServerRule
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 실제 도서관에 보내지 않고 기기 안의 서버로만 확인한다. */
class LibraryApiTest {
    @get:Rule
    val serverRule = MockWebServerRule()

    private val server get() = serverRule.server
    private val problems = mutableListOf<String>()

    private fun createApi(client: OkHttpClient = libraryHttpClient) = LibraryApi(
        endpoint = server.url("/library"),
        callFactory = client,
        logProblem = { problem -> synchronized(problems) { problems += problem } },
    )

    private fun enqueue(body: String = "", code: Int = 200) {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    private suspend fun LibraryApi.findTitle(page: Int = 1) =
        find(BookSearchField.TITLE, "데미안 & 헤세", page)

    private fun assertFailed(failure: BookSearchFailure, answer: LibraryAnswer) {
        assertEquals(LibraryAnswer.Failed(failure), answer)
        val visibleTexts = problems + answer.toString()
        visibleTexts.forEach { text ->
            listOf(FAKE_KEY, "데미안", "SearchApi", "http://", "https://").forEach { secret ->
                assertFalse(text, text.contains(secret))
            }
        }
    }

    @Test
    fun request_isSentInTheBody_notInTheAddress() = runTest {
        enqueue(librarySample("title-page1"))

        val answer = createApi().findTitle(page = 3) as LibraryAnswer.Found

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/library", request.target)
        assertEquals("application/json", request.headers["Content-Type"]?.substringBefore(';'))
        assertNull(request.headers["Authorization"])
        assertEquals("""{"field":"title","query":"데미안 & 헤세","page":3}""", request.body?.utf8())
        assertEquals(10, answer.page.books.size)
        assertFalse(answer.page.isLast)
        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun longQuery_isCutToTheProxyLimit_withoutSplittingAnEmoji() = runTest {
        repeat(2) { enqueue(librarySample("no-result")) }

        createApi().find(BookSearchField.AUTHOR, "a".repeat(150), 1)
        createApi().find(BookSearchField.ISBN, "a".repeat(99) + "\uD83D\uDCD6", 1)

        assertEquals(
            """{"field":"author","query":"${"a".repeat(100)}","page":1}""",
            server.takeRequest().body?.utf8(),
        )
        assertEquals(
            """{"field":"isbn","query":"${"a".repeat(99)}","page":1}""",
            server.takeRequest().body?.utf8(),
        )
    }

    @Test
    fun noAddress_isUnavailable_andSendsNothing() = runTest {
        val api = LibraryApi(endpoint = null, callFactory = libraryHttpClient)

        assertFailed(BookSearchFailure.UNAVAILABLE, api.findTitle())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun theLastPageTheProxyAccepts_isTheLastPage() = runTest {
        enqueue("""{"TOTAL_COUNT":"99999","docs":[{"TITLE":"a"}]}""")

        assertTrue((createApi().findTitle(page = 500) as LibraryAnswer.Found).page.isLast)
    }

    @Test
    fun rejectedSession_isRenewedOnce() = runTest {
        enqueue(code = 401)
        enqueue(librarySample("isbn13"))
        val sessions = FakeSessionTokens("old", "new")
        val api = LibraryApi(server.url("/library"), libraryHttpClient, sessions)

        assertTrue(api.findTitle() is LibraryAnswer.Found)

        assertEquals("Bearer old", server.takeRequest().headers["Authorization"])
        assertEquals("Bearer new", server.takeRequest().headers["Authorization"])
        assertEquals(listOf<String?>("old"), sessions.rejected)
    }

    @Test
    fun sessionRejectedTwice_fails_withoutAThirdRequest() = runTest {
        repeat(2) { enqueue(code = 401) }
        val api = LibraryApi(server.url("/library"), libraryHttpClient, FakeSessionTokens("a", "b"))

        assertFailed(BookSearchFailure.OTHER, api.findTitle())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun lastPage_isKnownFromTheTotalCount() = runTest {
        enqueue(librarySample("isbn13"))
        enqueue(librarySample("no-result"))
        // 전체 536건은 20권씩 27쪽이다.
        enqueue(librarySample("title-page1"))
        enqueue(librarySample("title-page1"))

        val api = createApi()
        val lastFlags = listOf(1, 1, 26, 27).map { page ->
            (api.findTitle(page) as LibraryAnswer.Found).page.isLast
        }

        assertEquals(listOf(true, true, false, true), lastFlags)
    }

    @Test
    fun rejectedKey_isUnavailable_andNotRetried() = runTest {
        enqueue(librarySample("error-010"))
        enqueue(librarySample("error-011"))

        assertFailed(BookSearchFailure.UNAVAILABLE, createApi().findTitle())
        assertFailed(BookSearchFailure.UNAVAILABLE, createApi().findTitle())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun otherLibraryErrors_4xx_andMalformedBody_areNotRetried() = runTest {
        enqueue(librarySample("error-012"))
        enqueue(code = 404)
        enqueue("<html>$FAKE_KEY</html>")
        enqueue("""{"docs": [ "$FAKE_KEY""")

        repeat(4) { assertFailed(BookSearchFailure.OTHER, createApi().findTitle()) }
        assertEquals(4, server.requestCount)
        assertTrue("library error 012" in problems)
    }

    @Test
    fun serverError_isRetriedOnce() = runTest {
        enqueue(code = 503)
        enqueue(librarySample("isbn13"))
        assertTrue(createApi().findTitle() is LibraryAnswer.Found)
        assertEquals(2, server.requestCount)

        enqueue(code = 500)
        enqueue(code = 502)
        assertFailed(BookSearchFailure.OTHER, createApi().findTitle())
        assertEquals(4, server.requestCount)
    }

    @Test
    fun redirect_isNotFollowed() = runTest {
        server.enqueue(
            MockResponse.Builder()
                .code(302)
                .addHeader("Location", server.url("/elsewhere").toString())
                .build(),
        )

        assertFailed(BookSearchFailure.OTHER, createApi().findTitle())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun timeout_isRetriedOnce_andDoesNotLeakTheAddress() = runTest {
        repeat(2) {
            server.enqueue(MockResponse.Builder().headersDelay(5, TimeUnit.SECONDS).build())
        }
        val hurriedClient = libraryHttpClient.newBuilder()
            .callTimeout(100, TimeUnit.MILLISECONDS)
            .build()

        assertFailed(BookSearchFailure.OTHER, createApi(hurriedClient).findTitle())
        assertEquals(2, problems.size)
    }

    @Test
    fun brokenConnection_isOther_butMissingNetworkIsOffline() = runTest {
        repeat(4) {
            server.enqueue(
                MockResponse.Builder().onRequestStart(SocketEffect.CloseSocket()).build(),
            )
        }
        assertFailed(BookSearchFailure.OTHER, createApi().findTitle())

        listOf(
            UnknownHostException("www.nl.go.kr?cert_key=$FAKE_KEY"),
            NoRouteToHostException("cert_key=$FAKE_KEY"),
        ).forEach { exception ->
            val offlineClient = OkHttpClient.Builder().addInterceptor { throw exception }.build()
            assertFailed(BookSearchFailure.OFFLINE, createApi(offlineClient).findTitle())
        }
    }

    @Test
    fun tooLargeBody_isRejected() = runTest {
        enqueue("가".repeat(1024 * 1024))

        assertFailed(BookSearchFailure.OTHER, createApi().findTitle())
        assertEquals(listOf("too large"), problems)
    }

    @Test
    fun cancelledSearch_cancelsTheCall() = runBlocking<Unit> {
        server.enqueue(MockResponse.Builder().headersDelay(5, TimeUnit.SECONDS).build())
        val client = libraryHttpClient.newBuilder().build()
        val job = CoroutineScope(Dispatchers.Default).launch { createApi(client).findTitle() }
        server.takeRequest()

        job.cancelAndJoin()

        // 끊긴 요청은 다시 보내지 않는다.
        assertNull(server.takeRequest(700, TimeUnit.MILLISECONDS))
    }

    private companion object {
        const val FAKE_KEY = "fake-key-for-test"
    }
}
