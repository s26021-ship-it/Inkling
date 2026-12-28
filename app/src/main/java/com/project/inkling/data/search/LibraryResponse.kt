package com.project.inkling.data.search

import com.project.inkling.data.cover.libraryCoverUrlOrNull
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.toIsbn13OrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal sealed interface LibraryResponse {
    /** [receivedCount]는 읽지 못해 뺀 책까지 센 수다. */
    data class Books(
        val books: List<BookSearchResult>,
        val receivedCount: Int,
        val totalCount: Int?,
    ) : LibraryResponse

    /** 도서관이 오류를 HTTP 200으로 보냈다. */
    data class Error(val code: String) : LibraryResponse

    data object Malformed : LibraryResponse
}

// 칸이 비었거나 형식이 다른 책이 있어도 나머지 책은 읽는다.
internal fun parseLibraryResponse(body: String): LibraryResponse {
    val root = try {
        Json.parseToJsonElement(body) as? JsonObject
    } catch (_: IllegalArgumentException) {
        // 예외 메시지에 받은 글이 들어 있어 밖으로 넘기지 않는다.
        null
    } ?: return LibraryResponse.Malformed

    val errorCode = root.text("ERR_CODE")
    if (errorCode != null || root.text("RESULT") == "ERROR") {
        // 정해진 형식의 코드만 로그에 남을 수 있게 한다.
        return LibraryResponse.Error(errorCode?.takeIf(ERROR_CODE::matches).orEmpty())
    }
    val books = root["docs"] as? JsonArray ?: return LibraryResponse.Malformed
    return LibraryResponse.Books(
        books = books.mapNotNull(::toSearchResult),
        receivedCount = books.size,
        totalCount = root.text("TOTAL_COUNT")?.toIntOrNull(),
    )
}

private fun toSearchResult(element: JsonElement): BookSearchResult? {
    val book = element as? JsonObject ?: return null
    val title = book.text("TITLE", TITLE_MAX_LENGTH) ?: return null
    return BookSearchResult(
        title = titleWithVolume(title, book.text("VOL", VOLUME_MAX_LENGTH)),
        author = book.text("AUTHOR", AUTHOR_MAX_LENGTH)?.let(::writerNamesOf).orEmpty(),
        publisher = book.text("PUBLISHER", PUBLISHER_MAX_LENGTH),
        publishYear = book.text("PUBLISH_PREDATE")?.let(::publishYearOf),
        pageCount = book.text("PAGE")?.let(::pageCountOf),
        isbn13 = book.text("EA_ISBN")?.let(::toIsbn13OrNull),
        // 화면 상태와 책장 DB에 그대로 저장되므로 길이를 제한한다.
        description = book.text("BOOK_INTRODUCTION", DESCRIPTION_MAX_LENGTH),
        coverUrl = book.text("TITLE_URL")?.let(::libraryCoverUrlOrNull)?.toString(),
    )
}

// 권차가 따로 오므로 붙이지 않으면 여러 권이 같은 제목으로 보인다.
private fun titleWithVolume(title: String, volume: String?): String {
    return if (volume == null || hasVolume(title, volume)) title else "$title $volume"
}

// "해리 포터 11"의 끝 "1"은 권차 "1"이 아니라 더 긴 수의 일부다.
private fun hasVolume(title: String, volume: String): Boolean {
    if (!title.endsWith(volume)) return false
    val isPartOfNumber = volume.first().isDigit() &&
        title.getOrNull(title.length - volume.length - 1)?.isDigit() == true
    return !isPartOfNumber
}

private fun publishYearOf(date: String): Int? =
    PUBLISH_DATE.find(date)?.groupValues?.get(1)?.toInt()?.takeIf { year -> year > 0 }

// "232", "217 p.", "[28] p."만 읽는다. "약 290페이지 내외"나 전자책의 "1"은 쪽수가 아니다.
private fun pageCountOf(text: String): Int? =
    PAGE_COUNT.matchEntire(text)?.groupValues?.get(1)?.toInt()?.takeIf { count -> count > 1 }

private fun JsonObject.text(name: String, maxLength: Int = VALUE_MAX_LENGTH): String? {
    val text = (this[name] as? JsonPrimitive)?.contentOrNull
        ?.replace(WHITESPACES, " ")
        ?.trim()
        ?.ifEmpty { null }
        ?: return null
    if (text.length <= maxLength) return text
    // 이모지처럼 두 칸을 쓰는 글자의 가운데를 자르지 않는다.
    val end = if (text[maxLength - 1].isHighSurrogate()) maxLength - 1 else maxLength
    return text.substring(0, end)
}

private val WHITESPACES = Regex("""\s+""")
private val ERROR_CODE = Regex("[0-9]{3}")
private val PUBLISH_DATE = Regex("^([0-9]{4})[0-9]{4}$")
private val PAGE_COUNT = Regex("""\[?([0-9]{1,5})]?\s*(?:p\.?|쪽|면)?""")
private const val TITLE_MAX_LENGTH = 300
private const val VOLUME_MAX_LENGTH = 50
private const val AUTHOR_MAX_LENGTH = 300
private const val PUBLISHER_MAX_LENGTH = 100
private const val DESCRIPTION_MAX_LENGTH = 2_000
private const val VALUE_MAX_LENGTH = 1_000
