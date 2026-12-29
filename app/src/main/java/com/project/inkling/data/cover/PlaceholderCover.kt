package com.project.inkling.data.cover

import com.project.inkling.data.search.SharedRequests
import com.project.inkling.data.search.await
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.Request
import okhttp3.Response
import okio.ByteString.Companion.toByteString

/** 표지가 아닌 이미지. 크기와 내용 전체의 해시가 모두 같아야 같은 것으로 본다. */
internal data class PlaceholderImage(val size: Long, val sha256: String)

// 도서관이 표지 없는 책에 주는 "국립중앙도서관" 로고(105x140 JPEG). 2026-12-29에 받아 확인했다.
internal val LIBRARY_PLACEHOLDER = PlaceholderImage(
    size = 2625,
    sha256 = "c061ec0076267e1775f26fdd4b3b7f5f500bdca647a74dc5564be23a4a1497dc",
)

internal class PlaceholderCoverException : IOException("placeholder cover")

// 크기가 다르다고 알려 온 답은 본문을 읽지 않는다. 읽은 만큼은 답에 그대로 남는다.
internal fun Response.isPlaceholder(placeholder: PlaceholderImage): Boolean {
    val length = body.contentLength()
    if (length != -1L && length != placeholder.size) return false
    val bytes = peekBody(placeholder.size + 1).bytes()
    return bytes.size.toLong() == placeholder.size &&
        bytes.toByteString().sha256().hex() == placeholder.sha256
}

/**
 * 도서관 표지 주소가 기본 이미지를 주는지 알아본다. 진짜 표지는 본문을 받지 않고 끊는다.
 * 기본 이미지는 [CoverGuard]가 걸러 화면에 그리거나 저장하지 않는다. 답은 메모리에만 둔다.
 */
internal class LibraryCoverCheck(
    private val callFactory: Call.Factory,
    applicationScope: CoroutineScope,
    private val toAllowedUrl: (String) -> HttpUrl? = ::libraryCoverUrlOrNull,
) {
    private val sharedRequests = SharedRequests<String, Boolean>(applicationScope)
    private val lock = Any()
    private val verdicts = LinkedHashMap<String, Boolean>(16, 0.75f, true)

    // 도서관 주소가 아니거나 알아보지 못하면 false다. 알아보지 못한 것은 다음에 다시 묻는다.
    suspend fun isPlaceholder(coverUrl: String): Boolean {
        val url = toAllowedUrl(coverUrl) ?: return false
        synchronized(lock) { verdicts[coverUrl] }?.let { return it }
        return sharedRequests.await(coverUrl, onStopped = false) {
            val verdict: Boolean? = callFactory.newCall(Request(url = url)).await(
                onFailure = { exception -> true.takeIf { exception is PlaceholderCoverException } },
                read = { response -> false.takeIf { response.isSuccessful } },
            )
            if (verdict != null) remember(coverUrl, verdict)
            verdict == true
        }
    }

    /** 이미 기본 이미지로 확인한 주소다. 새로 요청하지 않는다. */
    fun isKnownPlaceholder(coverUrl: String): Boolean =
        synchronized(lock) { verdicts[coverUrl] == true }

    // 둘러본 책의 주소도 검색 기록이라 모든 기록을 지울 때 함께 비운다.
    fun clear() = synchronized(lock) { verdicts.clear() }

    private fun remember(coverUrl: String, verdict: Boolean) = synchronized(lock) {
        verdicts[coverUrl] = verdict
        if (verdicts.size > MAX_VERDICTS) verdicts.remove(verdicts.keys.first())
    }

    private companion object {
        const val MAX_VERDICTS = 200
    }
}
