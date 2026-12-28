package com.project.inkling.ui.quote.save

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.theme.InklingCoverColor

@Immutable
data class BookPickerUiState(
    val queryState: TextFieldState,
    // 책 목록을 처음 받기 전에는 빈 상태를 보이지 않는다.
    val isLoading: Boolean = true,
    val books: List<PickableBookUiState> = emptyList(),
    // 책장에 한 권도 없다. 검색 결과가 없는 것과 다르다.
    val hasNoBooks: Boolean = false,
)

@Immutable
data class PickableBookUiState(
    val id: String,
    val title: String,
    val author: String,
    val coverColor: InklingCoverColor? = null,
    val coverImage: BookCoverImage? = null,
)
