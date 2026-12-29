package com.project.inkling.data.cover

import com.project.inkling.data.search.libraryHttpClient
import java.io.IOException
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test

class LibraryCoverSourceTest {
    @get:Rule
    val serverRule = MockWebServerRule()

    private val server get() = serverRule.server
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .addInterceptor(CoverGuard(isAllowed = { it.host == server.hostName }, maxBytes = 1_000))
        .build()
    private val source = LibraryCoverSource(client, toAllowedUrl = { it.toHttpUrlOrNull() })

    private fun imageOf(size: Int) = ByteArray(size) { it.toByte() }

    @Test
    fun onlyLibraryAddresses_areAllowed_overHttps() {
        mapOf(
            "http://www.nl.go.kr/a.jpg" to "https://www.nl.go.kr/a.jpg",
            "https://nl.go.kr/a.png" to "https://nl.go.kr/a.png",
            " https://NL.go.kr/a.png " to "https://nl.go.kr/a.png",
            "https://evilnl.go.kr/a.jpg" to null,
            "https://nl.go.kr.example.com/a.jpg" to null,
            "https://example.com/nl.go.kr" to null,
            "https://user:pw@nl.go.kr/a.jpg" to null,
            "https://nl.go.kr:8443/a.jpg" to null,
            "file:///data/a.jpg" to null,
            "" to null,
        ).forEach { (raw, expected) ->
            assertEquals(raw, expected, libraryCoverUrlOrNull(raw)?.toString())
        }
    }

    @Test
    fun manyCovers_doNotTakeTheTurnOfASearch() {
        assertNotSame(libraryHttpClient.dispatcher, coverHttpClient.dispatcher)
    }

    @Test
    fun cover_isReceivedWithoutAnyKey() = runTest {
        server.enqueue(MockResponse.Builder().body(Buffer().write(imageOf(1_000))).build())

        assertArrayEquals(imageOf(1_000), source.fetch(server.url("/a.jpg").toString()))
        assertEquals("/a.jpg", server.takeRequest().target)
    }

    @Test
    fun tooLargeCover_isRejected_withOrWithoutALength() = runTest {
        server.enqueue(MockResponse.Builder().body(Buffer().write(imageOf(1_001))).build())
        server.enqueue(MockResponse.Builder().chunkedBody(Buffer().write(imageOf(1_001)), 100).build())

        repeat(2) { assertNull(source.fetch(server.url("/a.jpg").toString())) }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun redirectAndError_giveNoCover() = runTest {
        server.enqueue(
            MockResponse.Builder().code(302).addHeader("Location", "https://example.com/").build(),
        )
        server.enqueue(MockResponse.Builder().code(404).build())

        repeat(2) { assertNull(source.fetch(server.url("/a.jpg").toString())) }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun guard_blocksOtherHosts_withoutTheAddressInTheMessage() {
        val request = Request("https://example.com/secret.jpg".toHttpUrl())

        val exception = assertThrows(IOException::class.java) { client.newCall(request).execute() }

        assertEquals("cover address not allowed", exception.message)
    }

    @Test
    fun onlyTheKakaoThumbnailHost_isAddedToTheAllowedAddresses() {
        val thumbnail = "https://search1.kakaocdn.net/thumb/R120x174.q85/?fname=http%3A%2F%2Ft1%2Fa"
        assertEquals(thumbnail, coverUrlOrNull(thumbnail)?.toString())
        assertNull(libraryCoverUrlOrNull(thumbnail))
        assertEquals("https://nl.go.kr/a.jpg", coverUrlOrNull("http://nl.go.kr/a.jpg")?.toString())

        listOf(
            "https://search1.kakaocdn.net.evil.com/a.jpg",
            "https://a.search1.kakaocdn.net/a.jpg",
            "https://kakaocdn.net/a.jpg",
            "https://t1.daumcdn.net/a.jpg",
            "http://search1.kakaocdn.net/a.jpg",
            "https://search1.kakaocdn.net:8443/a.jpg",
            "https://user:pw@search1.kakaocdn.net/a.jpg",
        ).forEach { address ->
            assertNull(address, coverUrlOrNull(address))
            assertFalse(address, isCoverUrl(address.toHttpUrl()))
        }
    }
}
