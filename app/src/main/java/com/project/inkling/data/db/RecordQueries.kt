package com.project.inkling.data.db

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.QuoteSort
import com.project.inkling.domain.ReadingStatus

/** 정렬과 검색어에 따라 바뀌는 조회다. 바깥에서 온 값은 모두 바인드하고 SQL에는 정해 둔 조각만 잇는다. */
internal object RecordQueries {
    // 정렬은 repository의 RecordOrder와 같고, 끝에 id를 붙여 언제나 한 가지 순서가 되게 한다.
    private const val RECENTLY_ADDED = "Book.createdAt DESC, Book.id"
    private const val BY_TITLE = "Book.title COLLATE NOCASE, $RECENTLY_ADDED"
    private const val LATEST_QUOTES = "Quote.createdAt DESC, Quote.savedOrder, Quote.id"
    private const val QUOTES_BY_PAGE =
        "Quote.page IS NULL, Quote.page, Quote.createdAt, Quote.savedOrder, Quote.id"

    // 앞 표부터 읽게 하는 CROSS JOIN이라 createdAt 인덱스 순서로 훑다가 찾으면 멈춘다.
    private const val VISIBLE_QUOTES =
        "FROM Quote CROSS JOIN Book ON Book.id = Quote.bookId WHERE Quote.deletedAt IS NULL"

    // 문장이 없는 책도 0으로 나오도록 하위 쿼리로 센다.
    private const val BOOKS_WITH_COUNTS =
        "SELECT Book.*, (SELECT COUNT(*) FROM Quote " +
            "WHERE Quote.bookId = Book.id AND Quote.deletedAt IS NULL) AS quoteCount FROM Book"

    fun books(
        query: String = "",
        status: ReadingStatus? = null,
        sort: BookSort = BookSort.RECENTLY_ADDED,
    ): SupportSQLiteQuery {
        val order = when (sort) {
            BookSort.RECENTLY_ADDED -> RECENTLY_ADDED
            BookSort.RATING_HIGH -> "Book.rating IS NULL, Book.rating DESC, $RECENTLY_ADDED"
            BookSort.RATING_LOW -> "Book.rating IS NULL, Book.rating, $RECENTLY_ADDED"
            BookSort.TITLE -> BY_TITLE
        }
        val builder = SqlBuilder("$BOOKS_WITH_COUNTS WHERE 1")
        if (status != null) builder.append(" AND Book.status = ?", status.name)
        return builder
            .appendSearch(query, "Book.title", "Book.author")
            .append(" ORDER BY $order")
            .build()
    }

    fun quotes(query: String, sort: QuoteSort): SupportSQLiteQuery {
        val order = when (sort) {
            QuoteSort.LATEST -> LATEST_QUOTES
            QuoteSort.BOOK -> "$BY_TITLE, $QUOTES_BY_PAGE"
        }
        return visibleQuotes("SELECT Quote.*", query)
            .append(" ORDER BY $order")
            .build()
    }

    fun quote(quoteId: String): SupportSQLiteQuery {
        return visibleQuotes("SELECT Quote.*")
            .append(" AND Quote.id = ?", quoteId)
            .build()
    }

    fun recentQuotes(limit: Int): SupportSQLiteQuery {
        return visibleQuotes("SELECT Quote.*")
            .append(" ORDER BY $LATEST_QUOTES LIMIT ?", limit)
            .build()
    }

    fun bookQuotes(bookId: String, sort: BookQuoteSort): SupportSQLiteQuery {
        val order = when (sort) {
            BookQuoteSort.PAGE -> QUOTES_BY_PAGE
            BookQuoteSort.LATEST -> LATEST_QUOTES
        }
        return SqlBuilder("SELECT * FROM Quote WHERE deletedAt IS NULL")
            .append(" AND bookId = ? ORDER BY $order", bookId)
            .build()
    }

    // [before]보다 먼저 모은 문장 가운데 가장 최근 것의 시각이다. [before]가 null이면 전체에서 찾는다.
    fun newestTime(query: String, before: Long?): SupportSQLiteQuery {
        val builder = visibleQuotes("SELECT Quote.createdAt", query)
        if (before != null) builder.append(" AND Quote.createdAt < ?", before)
        return builder
            .append(" ORDER BY Quote.createdAt DESC LIMIT 1")
            .build()
    }

    // [period]는 앞 끝을 넣고 뒤 끝을 뺀다.
    fun countInPeriod(period: OpenEndRange<Long>, query: String = ""): SupportSQLiteQuery {
        return visibleQuotes("SELECT COUNT(*)", query)
            .appendPeriod(period)
            .build()
    }

    fun quotesInPeriod(
        period: OpenEndRange<Long>,
        query: String,
        limit: Int,
    ): SupportSQLiteQuery {
        return visibleQuotes("SELECT Quote.*", query)
            .appendPeriod(period)
            .append(" ORDER BY $LATEST_QUOTES LIMIT ?", limit)
            .build()
    }

    fun countsByBook(query: String, limit: Int): SupportSQLiteQuery {
        return visibleQuotes("SELECT Quote.bookId, Book.title, COUNT(*) AS quoteCount", query)
            .append(" GROUP BY Book.id ORDER BY $BY_TITLE LIMIT ?", limit)
            .build()
    }

    fun quotesOfBook(bookId: String, query: String, limit: Int): SupportSQLiteQuery {
        return visibleQuotes("SELECT Quote.*", query)
            .append(" AND Quote.bookId = ? ORDER BY $QUOTES_BY_PAGE LIMIT ?", bookId, limit)
            .build()
    }

    private fun visibleQuotes(selection: String, query: String = ""): SqlBuilder {
        return SqlBuilder("$selection $VISIBLE_QUOTES")
            .appendSearch(query, "Quote.text", "Quote.thought", "Book.title", "Book.author")
    }

    private fun SqlBuilder.appendPeriod(period: OpenEndRange<Long>): SqlBuilder {
        return append(
            " AND Quote.createdAt >= ? AND Quote.createdAt < ?",
            period.start,
            period.endExclusive,
        )
    }
}

private class SqlBuilder(start: String) {
    private val sql = StringBuilder(start)
    private val bindings = mutableListOf<Any>()

    fun append(part: String, vararg values: Any): SqlBuilder {
        sql.append(part)
        bindings.addAll(values)
        return this
    }

    // 검색어를 LIKE 기호로 풀지 않고 글자 그대로 찾는다. 빈 검색어는 모두와 맞는다.
    fun appendSearch(query: String, vararg columns: String): SqlBuilder {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return this

        val pattern = "%${trimmedQuery.replace(LIKE_SYMBOLS, "\\\\$0")}%"
        if (pattern.toByteArray().size <= MAX_LIKE_PATTERN_BYTES) {
            appendAnyOf(columns.map { column -> "$column LIKE ? ESCAPE '\\'" }, pattern)
        } else {
            appendAnyOf(columns.map { "instr(lower($it), lower(?)) > 0" }, trimmedQuery)
        }
        return this
    }

    fun build(): SupportSQLiteQuery = SimpleSQLiteQuery(sql.toString(), bindings.toTypedArray())

    private fun appendAnyOf(conditions: List<String>, searched: String) {
        sql.append(conditions.joinToString(separator = " OR ", prefix = " AND (", postfix = ")"))
        repeat(conditions.size) { bindings.add(searched) }
    }

    private companion object {
        // 더 긴 패턴은 SQLite가 오류로 거절한다(SQLITE_MAX_LIKE_PATTERN_LENGTH).
        const val MAX_LIKE_PATTERN_BYTES = 50_000
        val LIKE_SYMBOLS = Regex("""[\\%_]""")
    }
}
