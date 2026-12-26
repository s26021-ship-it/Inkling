package com.project.inkling.ui.quote.list

import androidx.compose.foundation.text.input.TextFieldState
import com.project.inkling.domain.QuoteSort
import java.time.YearMonth

data class QuoteListUiState(
    val content: QuoteListContent = QuoteListContent.Loading,
    val editedToastId: Long? = null,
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
