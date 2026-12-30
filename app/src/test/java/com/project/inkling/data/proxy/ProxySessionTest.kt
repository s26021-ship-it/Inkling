package com.project.inkling.data.proxy

import com.project.inkling.data.search.libraryHttpClient
import com.project.inkling.domain.CurrentTime
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ProxySessionTest {
    @get:Rule
    val serverRule = MockWebServerRule()

    private val server get() = serverRule.server
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var now = Instant.parse("2026-01-01T00:00:00Z")
    private val currentTime = object : CurrentTime {
        override fun now(): Instant = this@ProxySessionTest.now
        override fun zone(): ZoneId = ZoneOffset.UTC
    }

    @After
    fun tearDown() = scope.cancel()

    private fun session(proof: SessionProof = SessionProof { Proof.Debug("debug-value") }) =
        ProxySession(server.url("/session"), libraryHttpClient, proof, scope, currentTime)

    private fun answer(token: String, code: Int = 200, delayMillis: Long = 0) {
        server.enqueue(
            MockResponse.Builder()
                .code(code)
                .body("""{"token":"$token","expiresInSeconds":3600}""")
                .headersDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build(),
        )
    }

    @Test
    fun debugProof_isPosted_andTheTokenIsReusedUntilShortlyBeforeItExpires() = runBlocking<Unit> {
        answer("1.a")
        answer("2.b")
        val session = session()

        assertEquals("1.a", session.token())
        now = now.plusSeconds(3539)
        assertEquals("1.a", session.token())
        now = now.plusSeconds(1)
        assertEquals("2.b", session.token())

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("""{"debugToken":"debug-value"}""", request.body?.utf8())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun integrityProof_isPostedWithItsHash() = runBlocking<Unit> {
        answer("1.a")

        session { Proof.Integrity("integrity-value", "hash-value") }.token()

        assertEquals(
            """{"integrityToken":"integrity-value","requestHash":"hash-value"}""",
            server.takeRequest().body?.utf8(),
        )
    }

    @Test
    fun concurrentRequests_issueOnce() = runBlocking<Unit> {
        answer("1.a", delayMillis = 300)
        val session = session()

        val tokens = List(5) { async(Dispatchers.Default) { session.token() } }.awaitAll()

        assertEquals(List(5) { "1.a" }, tokens)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun cancelledCaller_doesNotStopTheIssue() = runBlocking<Unit> {
        answer("1.a", delayMillis = 300)
        val session = session()
        val caller = launch(Dispatchers.Default) { session.token() }
        server.takeRequest()

        caller.cancelAndJoin()

        assertEquals("1.a", session.token())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun rejectedToken_isReplaced_onceForEveryCaller() = runBlocking<Unit> {
        answer("1.a")
        answer("2.b", delayMillis = 300)
        val session = session()
        session.token()

        val tokens = List(3) { async(Dispatchers.Default) { session.renew("1.a") } }.awaitAll()

        assertEquals(List(3) { "2.b" }, tokens)
        assertEquals("2.b", session.renew("1.a"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun failures_giveNothing_andWaitBeforeTryingAgain() = runBlocking<Unit> {
        answer("1.a", code = 503)
        answer("2.b")
        val session = session()

        assertNull(session.token())
        assertNull(session.token())
        assertEquals(1, server.requestCount)

        now = now.plusSeconds(30)
        assertEquals("2.b", session.token())
    }

    @Test
    fun rejectionWithoutAToken_doesNotIssueAgain() = runBlocking<Unit> {
        answer("1.a", code = 403)
        answer("2.b")
        val session = session()
        assertNull(session.token())

        assertNull(session.renew(null))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun slowIssue_doesNotHoldTheRequest_andTheNextOneUsesTheToken() = runBlocking<Unit> {
        answer("1.a")
        val ready = CompletableDeferred<Unit>()
        val session = ProxySession(
            endpoint = server.url("/session"),
            callFactory = libraryHttpClient,
            proof = {
                ready.await()
                Proof.Debug("debug-value")
            },
            applicationScope = scope,
            currentTime = currentTime,
            maxWaitMillis = 100,
        )

        assertNull(withTimeout(2_000) { session.token() })
        ready.complete(Unit)
        server.takeRequest()

        val token = withTimeout(5_000) {
            var issued = session.token()
            while (issued == null) issued = session.token()
            issued
        }
        assertEquals("1.a", token)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun unusableAnswer_isNotAToken() = runBlocking<Unit> {
        listOf("not json", """{"token":"a b","expiresInSeconds":3600}""", "x".repeat(20_000))
            .forEach { body ->
                server.enqueue(MockResponse.Builder().body(body).build())
                assertNull(session().token())
            }
    }

    @Test
    fun noProofOrNoAddress_sendsNothing() = runBlocking<Unit> {
        assertNull(session { null }.token())
        assertNull(session { error("no play store") }.token())
        assertNull(
            ProxySession(null, libraryHttpClient, { Proof.Debug("d") }, scope, currentTime).token(),
        )

        assertEquals(0, server.requestCount)
    }
}
