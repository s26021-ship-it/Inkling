package com.project.inkling.data.cover

import com.project.inkling.data.search.libraryHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.Source
import okio.buffer

// 도서관이 준 표지 주소만 https로 바꿔 돌려주고, 다른 곳의 주소면 null을 돌려준다.
internal fun libraryCoverUrlOrNull(rawUrl: String): HttpUrl? {
    val httpsUrl = rawUrl.trim().toHttpUrlOrNull()?.newBuilder()?.scheme("https")?.build()
    return httpsUrl?.takeIf(::isLibraryCoverUrl)
}

internal fun isLibraryCoverUrl(url: HttpUrl): Boolean {
    return url.isHttps &&
        (url.host == LIBRARY_DOMAIN || url.host.endsWith(".$LIBRARY_DOMAIN")) &&
        url.port == HttpUrl.defaultPort("https") &&
        url.username.isEmpty() &&
        url.password.isEmpty()
}

/**
 * 표지를 받는 통신. 화면에 보일 때와 기기에 저장할 때 같은 주소 제한과 크기 상한을 쓴다.
 *
 * 한 서버에 동시에 보내는 수가 정해져 있어, 검색과 요청 줄을 나눠 표지가 많아도 검색이 밀리지 않게 한다.
 */
internal val coverHttpClient: OkHttpClient by lazy {
    libraryHttpClient.newBuilder()
        .dispatcher(Dispatcher())
        .callTimeout(COVER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor(CoverGuard())
        .build()
}

/** 허용하지 않은 주소와 너무 큰 답을 막는다. 예외 메시지에는 주소를 넣지 않는다. */
internal class CoverGuard(
    private val isAllowed: (HttpUrl) -> Boolean = ::isLibraryCoverUrl,
    private val maxBytes: Long = MAX_COVER_BYTES,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!isAllowed(chain.request().url)) throw IOException("cover address not allowed")
        val response = chain.proceed(chain.request())
        val body = response.body
        if (body.contentLength() > maxBytes) {
            response.close()
            throw IOException("cover too large")
        }
        // 크기를 알리지 않거나 다르게 알릴 수 있어 읽으면서도 센다.
        val limitedBody = LimitedSource(body.source(), maxBytes)
            .buffer()
            .asResponseBody(body.contentType(), body.contentLength())
        return response.newBuilder().body(limitedBody).build()
    }
}

private class LimitedSource(source: Source, private val maxBytes: Long) : ForwardingSource(source) {
    private var readBytes = 0L

    override fun read(sink: Buffer, byteCount: Long): Long {
        val count = super.read(sink, byteCount)
        if (count > 0) readBytes += count
        if (readBytes > maxBytes) throw IOException("cover too large")
        return count
    }
}

private const val LIBRARY_DOMAIN = "nl.go.kr"
private const val COVER_TIMEOUT_SECONDS = 30L

// 받아 본 표지는 3.2MB까지 있었다.
private const val MAX_COVER_BYTES = 10L * 1024 * 1024
