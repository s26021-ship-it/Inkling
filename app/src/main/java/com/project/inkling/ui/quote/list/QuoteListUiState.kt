package com.project.inkling.ui.quote.list

import androidx.compose.foundation.text.input.TextFieldState
import com.project.inkling.domain.QuoteSort
import java.time.YearMonth

/** 상세에서 지우고 넘어온 삭제. [deletionId]는 이번 삭제만 가리킨다. */
data class PendingQuoteDeletion(
    val quoteId: String,
    val deletionId: Long,
)

data class QuoteListUiState(
    val content: QuoteListContent = QuoteListContent.Loading,
    val toast: QuoteListToast? = null,
)

sealed interface QuoteListContent {
    data object Loading : QuoteListContent

    // 모은 문장이 하나도 없다.
    data object Empty : QuoteListContent

    // [groups]가 비어 있으면 검색 결과가 없는 상태다.
    data class Content(
        val totalCount: Int,
        val sort: QuoteSort,
        val queryState: TextFieldState,
        val groups: List<QuoteGroup>,
    ) : QuoteListContent
}

data class QuoteListToast(
    val id: Long,
    val kind: Kind,
) {
    enum class Kind { DELETED, EDITED }
}

data class QuoteGroup(
    val key: String,
    val title: QuoteGroupTitle,
    val totalCount: Int,
    val quotes: List<QuoteListItem>,
    val hiddenCount: Int,
)

sealed interface QuoteGroupTitle {
    data class Month(val month: YearMonth) : QuoteGroupTitle

    data class Book(val title: String) : QuoteGroupTitle
}

data class QuoteListItem(
    val id: String,
    val text: String,
    val bookTitle: String,
    val author: String,
    val page: Int?,
)
