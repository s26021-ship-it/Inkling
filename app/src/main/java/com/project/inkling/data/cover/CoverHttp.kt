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

// 표지가 없거나 도서관 주소면 기본 이미지일 수 있어 보완을 물어본다.
internal fun mayNeedSupplement(coverUrl: String?): Boolean =
    coverUrl == null || libraryCoverUrlOrNull(coverUrl) != null

// 도서관이 준 표지 주소만 https로 바꿔 돌려주고, 다른 곳의 주소면 null을 돌려준다.
internal fun libraryCoverUrlOrNull(rawUrl: String): HttpUrl? {
    val httpsUrl = rawUrl.trim().toHttpUrlOrNull()?.newBuilder()?.scheme("https")?.build()
    return httpsUrl?.takeIf(::isLibraryCoverUrl)
}

internal fun isLibraryCoverUrl(url: HttpUrl): Boolean {
    return isPlainHttps(url) &&
        (url.host == LIBRARY_DOMAIN || url.host.endsWith(".$LIBRARY_DOMAIN"))
}

// 검색 프록시가 주는 카카오 썸네일. 정해진 호스트 하나만 받는다.
internal fun isKakaoThumbnailUrl(url: HttpUrl): Boolean {
    return isPlainHttps(url) && url.host == KAKAO_THUMBNAIL_HOST
}

/** 화면에 그리거나 기기에 받아도 되는 표지 주소. */
internal fun isCoverUrl(url: HttpUrl): Boolean = isLibraryCoverUrl(url) || isKakaoThumbnailUrl(url)

// 도서관 주소는 https로 바꿔 받고, 카카오 주소는 https로 온 것만 받는다.
internal fun coverUrlOrNull(rawUrl: String): HttpUrl? {
    return rawUrl.trim().toHttpUrlOrNull()?.takeIf(::isKakaoThumbnailUrl)
        ?: libraryCoverUrlOrNull(rawUrl)
}

private fun isPlainHttps(url: HttpUrl): Boolean {
    return url.isHttps &&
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

/** 허용하지 않은 주소, 너무 큰 답, 도서관 기본 이미지를 막는다. 예외 메시지에는 주소를 넣지 않는다. */
internal class CoverGuard(
    private val isAllowed: (HttpUrl) -> Boolean = ::isCoverUrl,
    private val maxBytes: Long = MAX_COVER_BYTES,
    private val placeholder: PlaceholderImage = LIBRARY_PLACEHOLDER,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!isAllowed(chain.request().url)) throw IOException("cover address not allowed")
        val response = chain.proceed(chain.request())
        val body = response.body
        if (body.contentLength() > maxBytes) {
            response.close()
            throw IOException("cover too large")
        }
        // 표지가 아니므로 그리거나 저장하기 전에 실패로 만든다. 디스크 캐시에도 남지 않는다.
        if (response.isPlaceholder(placeholder)) {
            response.close()
            throw PlaceholderCoverException()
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
private const val KAKAO_THUMBNAIL_HOST = "search1.kakaocdn.net"
private const val COVER_TIMEOUT_SECONDS = 30L

// 받아 본 표지는 3.2MB까지 있었다.
private const val MAX_COVER_BYTES = 10L * 1024 * 1024
