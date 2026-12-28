package com.project.inkling.ui.quote.edit

import androidx.compose.foundation.text.input.TextFieldState
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.domain.CoverColor

data class QuoteEditUiState(
    val content: QuoteEditContent = QuoteEditContent.Loading,
    val isLeaveDialogShown: Boolean = false,
    // 화면을 떠나라는 신호다. 한 번 쓰고 비운다.
    val exit: QuoteEditExit? = null,
)

sealed interface QuoteEditContent {
    data object Loading : QuoteEditContent

    data class Content(
        val textState: TextFieldState,
        val pageState: TextFieldState,
        val thoughtState: TextFieldState,
        val isEditingQuote: Boolean,
        val bookId: String,
        val bookTitle: String,
        val author: String,
        val coverColor: CoverColor?,
        val canSave: Boolean,
        val coverImage: BookCoverImage? = null,
    ) : QuoteEditContent
}

enum class QuoteEditExit { BACK, SAVED }
