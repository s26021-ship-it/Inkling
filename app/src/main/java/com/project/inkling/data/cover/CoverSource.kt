package com.project.inkling.data.cover

import com.project.inkling.data.search.await
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.Request

/** 표지 이미지를 받는다. 받지 못하면 예외가 아니라 null을 돌려준다. */
internal fun interface CoverSource {
    suspend fun fetch(coverUrl: String): ByteArray?
}

internal class LibraryCoverSource(
    private val callFactory: Call.Factory,
    private val toAllowedUrl: (String) -> HttpUrl? = ::libraryCoverUrlOrNull,
) : CoverSource {
    override suspend fun fetch(coverUrl: String): ByteArray? {
        val url = toAllowedUrl(coverUrl) ?: return null
        return callFactory.newCall(Request(url = url)).await(
            onFailure = { null },
            read = { response -> if (response.isSuccessful) response.body.bytes() else null },
        )
    }
}
