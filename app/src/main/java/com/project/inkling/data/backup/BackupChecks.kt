package com.project.inkling.data.backup

import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import java.time.DateTimeException
import java.time.LocalDate
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val MAX_BOOKS = 10_000
internal const val MAX_QUOTES = 50_000
internal const val MAX_DAILY_PICKS = 40_000

/**
 * 글 칸 하나의 상한. Compose는 높이가 16,777,215px를 넘는 화면을 그리다 종료된다. 모든 글자가 줄바꿈이면
 * 밀도 4, 글꼴 2배에서 한 글자가 줄 높이(sp)의 8배만큼 높이를 차지한다.
 *
 * 한 화면에 함께 그리는 긴 칸은 합쳐서 이 값까지만 받는다. 제목, 저자, 출판사를 더한 높이는 이렇다.
 * - 문장과 생각: 홈이 문장(36sp)을 그려 14,752,000px로 가장 크다.
 * - 감상: 감상 쓰기가 혼자(24sp) 그려 10,112,000px다.
 */
internal const val MAX_TEXT_LENGTH = 50_000

/** 제목, 저자, 출판사는 다른 긴 글과 함께 그려지므로 짧게 받는다. */
internal const val MAX_NAME_LENGTH = 1_000

/**
 * ISBN과 소개를 더한 상한. 책 검색이 저장하는 소개 2,000자와 ISBN 13자는 받아야 한다.
 *
 * 책 상세는 출판사, ISBN, 소개를 그림자 있는 카드에 그린다. 그림자가 카드와 같은 크기의 비트맵이라
 * 카드가 높으면 높이 한도보다 먼저 종료된다. 그래서 짧게 받고 줄바꿈도 공백으로 바꾼다.
 */
internal const val MAX_BOOK_INFO_LENGTH = 2_100

private const val MAX_ID_LENGTH = 200
private const val MAX_COVER_URL_LENGTH = 2_048

// 9999-12-31T23:59:59.999Z
private const val MAX_TIME_MILLIS = 253_402_300_799_999L

/**
 * 한 행의 글을 모두 더한 UTF-8 바이트의 상한. 커서 창(2MB)보다 큰 행은 저장은 되고 읽을 때 예외가 나서
 * 앱을 켤 때마다 종료된다. 뺀 4KB는 숫자 열과 커서 창이 스스로 쓰는 자리다.
 */
internal const val MAX_ROW_TEXT_BYTES = 2 * 1024 * 1024 - 4 * 1024

private val LINE_BREAK = Regex("[\\n\\r\\u000B\\u000C\\u0085\\u2028\\u2029]")
private val DATE_PATTERN = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

internal fun BackupFile.hasTooManyRecords(): Boolean {
    return books.size > MAX_BOOKS ||
        quotes.size > MAX_QUOTES ||
        dailyPicks.size > MAX_DAILY_PICKS
}

/** 파일로 만들기 전에 어림하는 크기. 파일에는 이름과 기호가 더해지므로 실제는 이보다 크다. */
internal fun BackupFile.textBytes(): Long {
    return books.sumOf { book -> storedBytes(*book.texts()) } +
        quotes.sumOf { quote -> storedBytes(*quote.texts()) }
}

// 백업을 만든 기기의 시간대가 앞서 있을 수 있어 내일까지는 받는다. 더 뒤의 기록은 그날의 문장을 미리 정해 버린다.
internal fun List<BackupDailyPick>.withoutFuture(today: LocalDate): List<BackupDailyPick> {
    val lastDate = today.plusDays(1)
    return filterNot { pick -> LocalDate.parse(pick.date).isAfter(lastDate) }
}

/**
 * 저장하면 앱이 읽다가 종료되거나 서로 맞지 않는 기록이 있으면 null이다.
 * 없어도 되는 표지 값이 틀린 것은 그 값만 비우고, 책 정보의 줄바꿈은 공백으로 바꾼다.
 */
internal fun BackupFile.checkedOrNull(): BackupFile? {
    val books = books.map { book -> book.withoutBrokenCover().withSingleLineInfo() }
    val bookIds = books.mapTo(HashSet(), BackupBook::id)
    val quoteIds = quotes.mapTo(HashSet(), BackupQuote::id)
    val pickDates = dailyPicks.mapTo(HashSet(), BackupDailyPick::date)
    val isIntact = bookIds.size == books.size &&
        quoteIds.size == quotes.size &&
        pickDates.size == dailyPicks.size &&
        books.all(BackupBook::isReadable) &&
        quotes.all { quote -> quote.isReadable() && quote.bookId in bookIds } &&
        dailyPicks.all { pick -> pick.date.isDate() && pick.quoteId in quoteIds }
    return if (isIntact) copy(books = books) else null
}

private fun BackupBook.isReadable(): Boolean {
    return id.isRecordId() &&
        BookSource.entries.any { it.name == source } &&
        ReadingStatus.entries.any { it.name == status } &&
        (rating == null || rating in Book.RATING_RANGE) &&
        listOfNotNull(startDate, endDate).all(String::isDate) &&
        listOfNotNull(reviewedAt, createdAt, updatedAt).all(Long::isTime) &&
        title.length <= MAX_NAME_LENGTH &&
        author.length <= MAX_NAME_LENGTH &&
        (publisher == null || publisher.length <= MAX_NAME_LENGTH) &&
        totalLength(isbn13, description) <= MAX_BOOK_INFO_LENGTH &&
        hasReadableTexts(*texts())
}

private fun BackupQuote.isReadable(): Boolean {
    return id.isRecordId() &&
        listOfNotNull(thoughtAt, createdAt, updatedAt).all(Long::isTime) &&
        totalLength(text, thought) <= MAX_TEXT_LENGTH &&
        hasReadableTexts(*texts())
}

private fun BackupBook.texts(): Array<String?> = arrayOf(
    id, title, author, publisher, isbn13, description, source, coverUrl, coverColor,
    status, startDate, endDate, review,
)

private fun BackupQuote.texts(): Array<String?> = arrayOf(id, bookId, text, thought)

private fun BackupBook.withoutBrokenCover(): BackupBook {
    return copy(
        coverUrl = coverUrl?.let(::cleanCoverUrlOrNull),
        coverColor = coverColor?.takeIf { CoverColor.fromHexOrNull(it) != null },
    )
}

private fun BackupBook.withSingleLineInfo(): BackupBook {
    return copy(
        publisher = publisher?.replace(LINE_BREAK, " "),
        isbn13 = isbn13?.replace(LINE_BREAK, " "),
        description = description?.replace(LINE_BREAK, " "),
    )
}

private fun cleanCoverUrlOrNull(coverUrl: String): String? {
    if (coverUrl.length > MAX_COVER_URL_LENGTH) return null
    return coverUrl.toHttpUrlOrNull()
        ?.takeIf { url -> url.username.isEmpty() && url.password.isEmpty() }
        ?.toString()
        // 정리하면서 글자를 %로 바꾸면 길어질 수 있다.
        ?.takeIf { cleanUrl -> cleanUrl.length <= MAX_COVER_URL_LENGTH }
}

private fun String.isRecordId(): Boolean = isNotBlank() && length <= MAX_ID_LENGTH

private fun Long.isTime(): Boolean = this in 0..MAX_TIME_MILLIS

private fun String.isDate(): Boolean {
    if (!DATE_PATTERN.matches(this)) return false
    return try {
        LocalDate.parse(this)
        true
    } catch (_: DateTimeException) {
        false
    }
}

private fun hasReadableTexts(vararg texts: String?): Boolean {
    return texts.all { text -> text == null || text.length <= MAX_TEXT_LENGTH } &&
        storedBytes(*texts) <= MAX_ROW_TEXT_BYTES
}

private fun totalLength(vararg texts: String?): Int = texts.sumOf { text -> text?.length ?: 0 }

internal fun storedBytes(vararg texts: String?): Long =
    texts.sumOf { text -> text?.storedBytes() ?: 0L }

// 짝이 없는 서로게이트를 toByteArray는 1바이트로 바꾸지만 SQLite는 3바이트로 저장하므로 직접 센다.
private fun String.storedBytes(): Long {
    var bytes = 0L
    var index = 0
    while (index < length) {
        val char = this[index]
        val isPair = char.isHighSurrogate() && getOrNull(index + 1)?.isLowSurrogate() == true
        bytes += when {
            isPair -> 4
            char.code < 0x80 -> 1
            char.code < 0x800 -> 2
            else -> 3
        }
        index += if (isPair) 2 else 1
    }
    return bytes
}
