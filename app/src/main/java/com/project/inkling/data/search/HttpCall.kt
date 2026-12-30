package com.project.inkling.data.search

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * 도서관 검색에 쓰는 통신. 검색어와 세션 토큰이 다른 곳으로 가지 않게 리다이렉트를 따르지 않고,
 * 디스크 캐시와 요청 로그를 두지 않는다.
 * 만드는 데 시간이 걸려 처음 요청할 때 만든다.
 */
internal val libraryHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()
}

/**
 * 답을 [read]로 읽고, 실패는 [onFailure]로 바꾼다. 부른 쪽이 취소되면 요청도 끊는다.
 *
 * 예외 메시지에 주소가 들어갈 수 있어 예외를 밖으로 던지지 않는다.
 */
internal suspend fun <T> Call.await(
    onFailure: (Exception) -> T,
    read: (Response) -> T,
): T = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resume(onFailure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                val answer = try {
                    response.use(read)
                } catch (exception: Exception) {
                    onFailure(exception)
                }
                continuation.resume(answer)
            }
        },
    )
}

private const val CALL_TIMEOUT_SECONDS = 10L
