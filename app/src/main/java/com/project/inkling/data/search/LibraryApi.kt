package com.project.inkling.data.search

import android.system.ErrnoException
import android.system.OsConstants
import com.project.inkling.data.proxy.SessionTokens
import com.project.inkling.data.proxy.awaitWithSession
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchField
import com.project.inkling.domain.BookSearchResult
import java.io.IOException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** 한 칸의 한 쪽. */
internal data class LibraryPage(val books: List<BookSearchResult>, val isLast: Boolean)

internal sealed interface LibraryAnswer {
    data class Found(val page: LibraryPage) : LibraryAnswer

    data class Failed(val failure: BookSearchFailure) : LibraryAnswer
}

/** 칸 하나에서 [page]번째 쪽(1부터)을 찾는다. 실패도 예외가 아니라 답으로 돌려준다. */
internal fun interface LibrarySource {
    suspend fun find(field: BookSearchField, query: String, page: Int): LibraryAnswer
}

/**
 * 프록시를 거친 국립중앙도서관 ISBN 서지정보 API. 인증키는 프록시에만 있고, 답은 도서관의 것 그대로다.
 *
 * 검색어는 주소가 아니라 본문에 담고, 요청, 주소, 예외를 로그나 돌려주는 값에 넣지 않는다.
 *
 * @param endpoint 주소 없이 빌드하면 null이고, 요청을 보내지 않는다.
 * @param logProblem 오류 종류만 받는다. 주소와 검색어는 넘기지 않는다.
 */
internal class LibraryApi(
    private val endpoint: HttpUrl?,
    private val callFactory: Call.Factory,
    private val sessions: SessionTokens = SessionTokens.None,
    private val logProblem: (String) -> Unit = {},
) : LibrarySource {
    override suspend fun find(field: BookSearchField, query: String, page: Int): LibraryAnswer {
        val url = endpoint ?: return LibraryAnswer.Failed(BookSearchFailure.UNAVAILABLE)
        val request = Request(url = url, body = requestBodyOf(field, query, page))
        val firstAttempt = send(request, page)
        val lastAttempt = if (firstAttempt.canRetry) {
            delay(RETRY_DELAY_MILLIS)
            send(request, page)
        } else {
            firstAttempt
        }
        return lastAttempt.answer
    }

    private fun requestBodyOf(field: BookSearchField, query: String, page: Int): RequestBody {
        val request = ProxyRequest(field.requestName, query.takeQueryLength(), page)
        return Json.encodeToString(request).encodeToByteArray().toRequestBody(JSON_TYPE)
    }

    // 프록시는 더 긴 검색어를 받지 않는다. 두 칸을 쓰는 글자의 가운데는 자르지 않는다.
    private fun String.takeQueryLength(): String {
        if (length <= MAX_QUERY_LENGTH) return this
        val isSplit = this[MAX_QUERY_LENGTH - 1].isHighSurrogate()
        return substring(0, if (isSplit) MAX_QUERY_LENGTH - 1 else MAX_QUERY_LENGTH)
    }

    private suspend fun send(request: Request, page: Int): Attempt {
        return callFactory.awaitWithSession(
            request = request,
            sessions = sessions,
            onFailure = ::toFailedAttempt,
            read = { response -> readAttempt(response, page) },
        )
    }

    private fun readAttempt(response: Response, page: Int): Attempt {
        if (!response.isSuccessful) {
            logProblem("http ${response.code}")
            return Attempt.failed(BookSearchFailure.OTHER, canRetry = response.code in 500..599)
        }
        val source = response.body.source()
        if (source.request(MAX_BODY_BYTES + 1)) {
            logProblem("too large")
            return Attempt.failed(BookSearchFailure.OTHER)
        }
        return when (val library = parseLibraryResponse(source.readUtf8())) {
            is LibraryResponse.Books -> Attempt(
                LibraryAnswer.Found(LibraryPage(library.books, isLast = isLastPage(library, page))),
            )

            is LibraryResponse.Error -> {
                logProblem("library error ${library.code}")
                val isKeyRejected = library.code in KEY_ERROR_CODES
                Attempt.failed(
                    if (isKeyRejected) BookSearchFailure.UNAVAILABLE else BookSearchFailure.OTHER,
                )
            }

            LibraryResponse.Malformed -> {
                logProblem("malformed")
                Attempt.failed(BookSearchFailure.OTHER)
            }
        }
    }

    private fun isLastPage(library: LibraryResponse.Books, page: Int): Boolean {
        // 프록시가 받는 마지막 쪽이다.
        if (library.receivedCount == 0 || page >= MAX_PAGE) return true
        val totalCount = library.totalCount ?: return library.receivedCount < PAGE_SIZE
        return page.toLong() * PAGE_SIZE >= totalCount
    }

    private fun toFailedAttempt(exception: Exception): Attempt {
        logProblem(exception.javaClass.simpleName)
        val failure =
            if (isOffline(exception)) BookSearchFailure.OFFLINE else BookSearchFailure.OTHER
        // 인증서가 맞지 않으면 다시 보내지 않는다.
        val canRetry = exception is IOException && exception !is SSLException
        return Attempt.failed(failure, canRetry)
    }

    private fun isOffline(exception: Exception): Boolean {
        return generateSequence<Throwable>(exception) { it.cause }
            .take(MAX_CAUSE_DEPTH)
            .any { cause ->
                cause is UnknownHostException || cause is NoRouteToHostException ||
                    (cause is ErrnoException && cause.errno == OsConstants.ENETUNREACH)
            }
    }

    @Serializable
    private class ProxyRequest(val field: String, val query: String, val page: Int)

    private class Attempt(val answer: LibraryAnswer, val canRetry: Boolean = false) {
        companion object {
            fun failed(failure: BookSearchFailure, canRetry: Boolean = false) =
                Attempt(LibraryAnswer.Failed(failure), canRetry)
        }
    }

    companion object {
        const val PAGE_SIZE = 20
        private val JSON_TYPE = "application/json".toMediaType()
        private const val MAX_QUERY_LENGTH = 100
        private const val MAX_PAGE = 500
        private const val RETRY_DELAY_MILLIS = 500L
        private const val MAX_BODY_BYTES = 2L * 1024 * 1024
        private const val MAX_CAUSE_DEPTH = 8

        // 키 누락과 잘못된 키
        private val KEY_ERROR_CODES = setOf("010", "011")
    }
}

private val BookSearchField.requestName: String
    get() = when (this) {
        BookSearchField.TITLE -> "title"
        BookSearchField.AUTHOR -> "author"
        BookSearchField.ISBN -> "isbn"
    }
