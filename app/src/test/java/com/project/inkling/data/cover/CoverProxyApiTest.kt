package com.project.inkling.data.cover

import com.project.inkling.data.search.FakeSessionTokens
import com.project.inkling.domain.BookSearchResult
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class CoverProxyApiTest {
    @get:Rule
    val serverRule = MockWebServerRule()

    private val server get() = serverRule.server
    private val book = BookSearchResult(
        title = "데미안",
        author = "헤르만 헤세",
        publisher = "민음사",
        isbn13 = "9788937460449",
    )

    private fun api() = CoverProxyApi(server.url("/cover"), coverProxyHttpClient)

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    @Test
    fun book_isSentInTheBody_notInTheAddress() = runTest {
        answer("""{"thumbnailUrl":"https://search1.kakaocdn.net/a?fname=b","contents":" 소개 "}""")

        assertEquals(
            CoverSupplement("https://search1.kakaocdn.net/a?fname=b", "소개"),
            api().find(book),
        )
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/cover", request.target)
        assertEquals("application/json", request.headers["Content-Type"]?.substringBefore(';'))
        assertEquals(
            """{"isbn":"9788937460449","title":"데미안","author":"헤르만 헤세","publisher":"민음사"}""",
            request.body?.utf8(),
        )
    }

    @Test
    fun sessionToken_isSent_andRenewedOnceWhenRejected() = runTest {
        answer("", code = 401)
        answer("""{"thumbnailUrl":null,"contents":null}""")
        val api = CoverProxyApi(
            server.url("/cover"),
            coverProxyHttpClient,
            FakeSessionTokens("old", "new"),
        )

        assertEquals(CoverSupplement(null, null), api.find(book))

        assertEquals("Bearer old", server.takeRequest().headers["Authorization"])
        assertEquals("Bearer new", server.takeRequest().headers["Authorization"])
    }

    @Test
    fun notFound_isAnAnswer_andOtherHostsAreDropped() = runTest {
        answer("""{"thumbnailUrl":null,"contents":null}""")
        answer("""{"thumbnailUrl":"https://t1.daumcdn.net/a","contents":""}""")

        repeat(2) { assertEquals(CoverSupplement(null, null), api().find(book)) }
    }

    @Test
    fun failures_giveNothing_withoutRetryOrRedirect() = runTest {
        answer("", code = 429)
        answer("", code = 502)
        server.enqueue(
            MockResponse.Builder().code(307).addHeader("Location", "https://example.com/").build(),
        )
        answer("not json")
        answer("""{"contents":"${"a".repeat(70_000)}"}""")

        repeat(5) { assertNull(api().find(book)) }

        assertEquals(5, server.requestCount)
    }

    @Test
    fun noAddress_orTooLittleToFindABook_sendsNothing() = runTest {
        assertNull(CoverProxyApi(null, coverProxyHttpClient).find(book))
        assertNull(api().find(BookSearchResult("데미안", "")))

        assertEquals(0, server.requestCount)
    }

    @Test
    fun missingOrTooLongPublisher_isLeftOut() = runTest {
        repeat(2) { answer("""{"thumbnailUrl":null,"contents":null}""") }

        api().find(book.copy(publisher = " "))
        api().find(book.copy(publisher = "가".repeat(301)))

        repeat(2) {
            assertEquals(
                """{"isbn":"9788937460449","title":"데미안","author":"헤르만 헤세"}""",
                server.takeRequest().body?.utf8(),
            )
        }
    }

    @Test
    fun cancellation_isPassedOn() = runTest {
        server.enqueue(MockResponse.Builder().onRequestStart(mockwebserver3.SocketEffect.Stall).build())
        var isReturned = false
        val job = launch {
            api().find(book)
            isReturned = true
        }
        testScheduler.runCurrent()

        job.cancel()
        job.join()

        assertEquals(false, isReturned)
    }
}
