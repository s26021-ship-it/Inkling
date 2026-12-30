package com.project.inkling.data.proxy

import com.project.inkling.data.search.await
import com.project.inkling.data.search.libraryHttpClient
import com.project.inkling.domain.CurrentTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** 프록시 요청에 붙이는 토큰. 받지 못하면 null이고, 요청은 토큰 없이 보낸다. */
internal interface SessionTokens {
    suspend fun token(): String?

    /** 프록시가 [rejectedToken]을 거절했을 때 새로 받는다. */
    suspend fun renew(rejectedToken: String?): String?

    object None : SessionTokens {
        override suspend fun token(): String? = null

        override suspend fun renew(rejectedToken: String?): String? = null
    }
}

/** 세션을 받으려고 보내는 증명. 값이 로그에 남지 않게 data class로 두지 않는다. */
internal sealed interface Proof {
    class Debug(val debugToken: String) : Proof

    class Integrity(val integrityToken: String, val requestHash: String) : Proof
}

/** 만들 수 없으면 null이다. */
internal fun interface SessionProof {
    suspend fun create(): Proof?
}

/**
 * 프록시 세션. 토큰은 메모리에만 두고 만료 전까지 다시 쓴다. 동시에 필요하면 한 번만 받는다.
 *
 * @param logProblem 오류 종류만 받는다. 증명과 토큰은 넘기지 않는다.
 * @param maxWaitMillis 요청이 발급을 기다리는 시간. 넘으면 토큰 없이 보내고 발급은 계속한다.
 */
internal class ProxySession(
    private val endpoint: HttpUrl?,
    private val callFactory: Call.Factory,
    private val proof: SessionProof,
    private val applicationScope: CoroutineScope,
    private val currentTime: CurrentTime,
    private val logProblem: (String) -> Unit = {},
    private val maxWaitMillis: Long = MAX_WAIT_MILLIS,
) : SessionTokens {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
    private val lock = Any()
    private var saved: Saved? = null
    private var issuing: Deferred<String?>? = null
    private var failedAtMillis: Long? = null

    override suspend fun token(): String? {
        if (endpoint == null) return null
        val work = synchronized(lock) {
            usableToken()?.let { return it }
            if (isWaitingAfterFailure()) return null
            // 부른 검색이 취소되거나 기다림이 끝나도 발급은 끝까지 해서 다음 요청이 쓴다.
            issuing ?: applicationScope.async(start = CoroutineStart.LAZY) { issue(endpoint) }
                .also { issuing = it }
        }
        return try {
            withTimeoutOrNull(maxWaitMillis) { work.await() }
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
            null
        }
    }

    override suspend fun renew(rejectedToken: String?): String? {
        // 토큰 없이 받은 거절은 발급이 안 되는 중이라 실패 대기를 풀지 않는다.
        if (rejectedToken != null) {
            synchronized(lock) {
                // 다른 요청이 이미 새로 받았으면 그것을 쓴다.
                if (saved?.token == rejectedToken) saved = null
                failedAtMillis = null
            }
        }
        return token()
    }

    private fun usableToken(): String? {
        val current = saved ?: return null
        val age = currentTime.now().toEpochMilli() - current.savedAtMillis
        return current.token.takeIf { age in 0 until current.usableMillis }
    }

    // 받지 못하는 기기에서 요청마다 다시 시도해 느려지거나 한도를 다 쓰지 않게 한다.
    private fun isWaitingAfterFailure(): Boolean {
        val failedAt = failedAtMillis ?: return false
        return currentTime.now().toEpochMilli() - failedAt in 0 until RETRY_WAIT_MILLIS
    }

    private suspend fun issue(url: HttpUrl): String? {
        var issued: Saved? = null
        try {
            issued = withTimeoutOrNull(ISSUE_TIMEOUT_MILLIS) { request(url) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logProblem(exception.javaClass.simpleName)
        } finally {
            synchronized(lock) {
                saved = issued
                failedAtMillis = currentTime.now().toEpochMilli().takeIf { issued == null }
                issuing = null
            }
        }
        return issued?.token
    }

    private suspend fun request(url: HttpUrl): Saved? {
        val body = when (val created = proof.create()) {
            null -> return null
            is Proof.Debug -> SessionRequest(debugToken = created.debugToken)
            is Proof.Integrity -> SessionRequest(
                integrityToken = created.integrityToken,
                requestHash = created.requestHash,
            )
        }
        val request = Request(
            url = url,
            body = json.encodeToString(body).encodeToByteArray().toRequestBody(JSON_TYPE),
        )
        return callFactory.newCall(request).await(
            onFailure = { exception ->
                logProblem(exception.javaClass.simpleName)
                null
            },
            read = ::readSession,
        )
    }

    private fun readSession(response: Response): Saved? {
        if (!response.isSuccessful) {
            logProblem("http ${response.code}")
            return null
        }
        val source = response.body.source()
        if (source.request(MAX_RESPONSE_BYTES + 1)) return null
        val answer = json.decodeFromString<SessionResponse>(source.readUtf8())
        // 헤더에 넣을 수 없는 값이면 요청을 만들다 예외가 난다.
        if (!TOKEN.matches(answer.token)) return null
        val usableSeconds = answer.expiresInSeconds - EXPIRY_MARGIN_SECONDS
        return Saved(
            token = answer.token,
            savedAtMillis = currentTime.now().toEpochMilli(),
            usableMillis = usableSeconds * 1000,
        )
    }

    @Serializable
    private class SessionRequest(
        val integrityToken: String? = null,
        val requestHash: String? = null,
        val debugToken: String? = null,
    )

    @Serializable
    private class SessionResponse(val token: String, val expiresInSeconds: Long)

    private class Saved(val token: String, val savedAtMillis: Long, val usableMillis: Long)

    private companion object {
        val JSON_TYPE = "application/json".toMediaType()
        val TOKEN = Regex("[A-Za-z0-9._=-]{1,2048}")
        const val EXPIRY_MARGIN_SECONDS = 60L
        const val RETRY_WAIT_MILLIS = 30_000L
        const val ISSUE_TIMEOUT_MILLIS = 15_000L
        const val MAX_WAIT_MILLIS = 3_000L
        const val MAX_RESPONSE_BYTES = 8L * 1024
    }
}

/** 프록시가 Google에 두 번 물어보는 시간까지 기다린다. */
internal val sessionHttpClient: OkHttpClient by lazy {
    libraryHttpClient.newBuilder()
        .dispatcher(Dispatcher())
        .callTimeout(SESSION_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()
}

private const val SESSION_TIMEOUT_SECONDS = 10L

/** 토큰을 붙여 보낸다. 401이면 한 번만 새로 받아 다시 보낸다. */
internal suspend fun <T> Call.Factory.awaitWithSession(
    request: Request,
    sessions: SessionTokens,
    onFailure: (Exception) -> T,
    read: (Response) -> T,
): T {
    val token = sessions.token()
    var isRejected = false
    val answer = newCall(request.authorized(token)).await(onFailure) { response ->
        isRejected = response.code == HTTP_UNAUTHORIZED
        read(response)
    }
    if (!isRejected) return answer
    val renewed = sessions.renew(token) ?: return answer
    return newCall(request.authorized(renewed)).await(onFailure, read)
}

private fun Request.authorized(token: String?): Request =
    if (token == null) this else newBuilder().header("Authorization", "Bearer $token").build()

private const val HTTP_UNAUTHORIZED = 401
