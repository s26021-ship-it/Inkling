package com.project.inkling.data.cover

import com.project.inkling.data.proxy.SessionTokens
import com.project.inkling.data.proxy.awaitWithSession
import com.project.inkling.data.search.libraryHttpClient
import com.project.inkling.domain.BookSearchResult
import java.util.concurrent.TimeUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** 프록시가 찾은 값. 찾지 못한 값은 null이다. */
internal data class CoverSupplement(val thumbnailUrl: String?, val contents: String?)

/** 표지와 책 소개를 찾는다. 답을 받지 못하면 예외가 아니라 null을 돌려준다. */
internal fun interface CoverProxy {
    suspend fun find(book: BookSearchResult): CoverSupplement?
}

/**
 * 표지·책 소개 프록시. 검색어가 되는 값은 주소가 아니라 본문에 담고, 로그를 남기지 않는다.
 * 세션이 거절된 401만 한 번 다시 보내고, 429를 포함한 다른 실패는 다시 보내지 않는다.
 *
 * @param endpoint 주소 없이 빌드하면 null이고, 요청을 보내지 않는다.
 */
internal class CoverProxyApi(
    private val endpoint: HttpUrl?,
    private val callFactory: Call.Factory,
    private val sessions: SessionTokens = SessionTokens.None,
) : CoverProxy {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    override suspend fun find(book: BookSearchResult): CoverSupplement? {
        val url = endpoint ?: return null
        val body = requestBodyOf(book) ?: return null
        val request = Request(url = url, body = body.toRequestBody(JSON_TYPE))
        return callFactory.awaitWithSession(
            request = request,
            sessions = sessions,
            onFailure = { null },
            read = ::readSupplement,
        )
    }

    // 프록시가 받지 않는 요청은 보내지 않는다.
    private fun requestBodyOf(book: BookSearchResult): ByteArray? {
        val isbn = book.isbn13?.takeIf { it.isNotBlank() }
        val title = book.title.trim().takeIf { it.isNotEmpty() && it.length <= MAX_TEXT_LENGTH }
        val author = book.author.trim().takeIf { it.isNotEmpty() && it.length <= MAX_TEXT_LENGTH }
        if (isbn == null && (title == null || author == null)) return null
        // 제목 대체 검색은 프록시가 출판사까지 맞춰 본다.
        val publisher = book.publisher?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= MAX_TEXT_LENGTH }
        val request = ProxyRequest(isbn, title, author, publisher)
        val body = json.encodeToString(request).encodeToByteArray()
        return body.takeIf { it.size <= MAX_REQUEST_BYTES }
    }

    private fun readSupplement(response: Response): CoverSupplement? {
        if (!response.isSuccessful) return null
        val source = response.body.source()
        if (source.request(MAX_RESPONSE_BYTES + 1)) return null
        val answer = json.decodeFromString<ProxyResponse>(source.readUtf8())
        return CoverSupplement(
            thumbnailUrl = answer.thumbnailUrl
                ?.toHttpUrlOrNull()
                ?.takeIf(::isKakaoThumbnailUrl)
                ?.toString(),
            contents = answer.contents?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    @Serializable
    private data class ProxyRequest(
        val isbn: String?,
        val title: String?,
        val author: String?,
        val publisher: String?,
    )

    @Serializable
    private data class ProxyResponse(val thumbnailUrl: String? = null, val contents: String? = null)

    private companion object {
        val JSON_TYPE = "application/json".toMediaType()

        // 프록시의 상한과 같다.
        const val MAX_TEXT_LENGTH = 300
        const val MAX_REQUEST_BYTES = 4096
        const val MAX_RESPONSE_BYTES = 64L * 1024
    }
}

/** 리다이렉트를 따르지 않는 설정은 도서관 통신과 같다. 프록시가 카카오를 거치는 시간까지 기다린다. */
internal val coverProxyHttpClient: OkHttpClient by lazy {
    libraryHttpClient.newBuilder()
        .dispatcher(Dispatcher())
        .callTimeout(PROXY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()
}

private const val PROXY_TIMEOUT_SECONDS = 15L
