package com.project.inkling.data.repository

import com.project.inkling.domain.QuoteSort
import com.project.inkling.domain.QuoteWithBook
import java.time.YearMonth
import java.time.ZoneId

/** 문장 목록에서 읽을 범위다. */
data class QuoteGroupRequest(
    val query: String,
    val sort: QuoteSort,
    // 접힌 묶음에서 보여 줄 문장 수다.
    val collapsedSize: Int,
    // 펼친 묶음의 [LoadedQuoteGroup.key]다.
    val expandedKeys: Set<String>,
    // 모든 묶음을 합쳐 읽을 문장 수다.
    val rowLimit: Int,
) {
    // 검색 결과는 접지 않는다.
    private val isSearching = query.isNotBlank()

    internal fun openSize(key: String, totalCount: Int): Int {
        return if (isSearching || key in expandedKeys) {
            totalCount
        } else {
            minOf(totalCount, collapsedSize)
        }
    }
}

/** 한 시점에 함께 읽은 목록이다. */
data class LoadedQuoteGroups(
    // 검색어와 관계없이 모은 문장 전체의 수다.
    val totalCount: Int,
    // 문장을 하나라도 읽은 묶음만 있다.
    val groups: List<LoadedQuoteGroup>,
    // 접힌 문장 말고도 [QuoteGroupRequest.rowLimit] 때문에 아직 읽지 않은 문장이 있다.
    val hasMore: Boolean,
)

data class LoadedQuoteGroup(
    val heading: QuoteGroupHeading,
    val totalCount: Int,
    // 접히지 않은 문장 수다. 아직 덜 읽었으면 [quotes]보다 많다.
    val openCount: Int,
    val quotes: List<QuoteWithBook>,
) {
    val key: String
        get() = heading.key
}

sealed interface QuoteGroupHeading {
    val key: String

    data class Month(val month: YearMonth) : QuoteGroupHeading {
        override val key: String
            get() = "month-$month"
    }

    data class Book(val bookId: String, val title: String) : QuoteGroupHeading {
        override val key: String
            get() = "book-$bookId"
    }
}

internal fun QuoteWithBook.groupHeading(sort: QuoteSort, zone: ZoneId): QuoteGroupHeading {
    return when (sort) {
        QuoteSort.LATEST -> QuoteGroupHeading.Month(YearMonth.from(quote.createdAt.atZone(zone)))
        QuoteSort.BOOK -> QuoteGroupHeading.Book(book.id, book.title)
    }
}
