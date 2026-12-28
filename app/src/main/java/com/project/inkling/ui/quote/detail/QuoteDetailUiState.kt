package com.project.inkling.ui.quote.detail

import androidx.compose.foundation.text.input.TextFieldState
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.domain.CoverColor
import java.time.LocalDate

data class QuoteDetailUiState(
    val content: QuoteDetailContent = QuoteDetailContent.Loading,
    val isMoreOpen: Boolean = false,
    val editedToastId: Long? = null,
    // 화면을 떠나라는 신호다. 한 번 쓰고 비운다.
    val exit: QuoteDetailExit? = null,
)

sealed interface QuoteDetailContent {
    data object Loading : QuoteDetailContent

    data class Content(
        val text: String,
        val page: Int?,
        val underlinedDate: LocalDate,
        val bookId: String,
        val bookTitle: String,
        val author: String,
        val coverColor: CoverColor?,
        val thought: QuoteThoughtState,
        val otherQuotes: List<OtherQuote>,
        val coverImage: BookCoverImage? = null,
    ) : QuoteDetailContent
}

sealed interface QuoteThoughtState {
    data class Read(val text: String, val date: LocalDate?) : QuoteThoughtState

    // 생각이 없거나 지금 쓰는 중이다.
    data class Write(val state: TextFieldState) : QuoteThoughtState
}

data class OtherQuote(
    val id: String,
    val text: String,
    val page: Int?,
)

sealed interface QuoteDetailExit {
    data object Back : QuoteDetailExit

    data class Deleted(val quoteId: String) : QuoteDetailExit
}
