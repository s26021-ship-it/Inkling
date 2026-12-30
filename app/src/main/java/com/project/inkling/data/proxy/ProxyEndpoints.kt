package com.project.inkling.data.proxy

import com.project.inkling.BuildConfig
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** 프록시 기준 주소 하나에서 만든 주소들. */
internal class ProxyEndpoints private constructor(private val base: HttpUrl) {
    val session = resolve("session")
    val library = resolve("library")
    val cover = resolve("cover")
    val terms = resolve("terms")
    val privacy = resolve("privacy")

    private fun resolve(segment: String): HttpUrl = base.newBuilder()
        .query(null)
        .fragment(null)
        .addPathSegment(segment)
        .build()

    companion object {
        /** 주소가 비었거나 http·https 주소가 아니면 null이다. */
        fun of(baseUrl: String): ProxyEndpoints? =
            baseUrl.trim().toHttpUrlOrNull()?.let(::ProxyEndpoints)
    }
}

/** 빌드할 때 넣은 주소. 넣지 않았으면 null이다. */
internal val proxyEndpoints: ProxyEndpoints? by lazy { ProxyEndpoints.of(BuildConfig.PROXY_URL) }
