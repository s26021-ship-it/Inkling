package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable

@Immutable
data class BookAddUiState(
    val query: TextFieldState,
    /** 문장 저장 중에 책을 고르러 온 상태. */
    val isSelecting: Boolean = false,
    val search: BookSearchState = BookSearchState.Idle,
    /** 방금 담은 책을 알리는 토스트의 id. */
    val toastId: Long? = null,
    /** 문장 저장에 돌려줄 책 id. 한 번 쓰고 비운다. */
    val selectedBookId: String? = null,
)
