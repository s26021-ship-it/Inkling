package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.domain.CoverColor

/** 직접 등록의 입력 칸. 값은 ViewModel이 가진다. */
@Immutable
data class BookRegisterFields(
    val title: TextFieldState,
    val author: TextFieldState,
    val publisher: TextFieldState,
    val pageCount: TextFieldState,
)

/** 제목과 저자가 같은, 이미 책장에 있는 책. */
@Immutable
data class SameBook(
    val bookId: String,
    val title: String,
    val author: String,
    val publisher: String?,
    val coverColor: CoverColor?,
    val quoteCount: Int,
    val coverImage: BookCoverImage? = null,
)

enum class BookRegisterSheet { Search, Color }

@Immutable
data class BookRegisterUiState(
    val fields: BookRegisterFields,
    val searchQuery: TextFieldState,
    /** null이면 표지 이미지 자리를 보여 준다. */
    val coverColor: CoverColor? = CoverColor.DEFAULT_MANUAL,
    /** 검색으로 채운 표지를 그대로 쓰는 상태. 표지 색 묶음 대신 출처 줄을 보여 준다. */
    val isCoverFetched: Boolean = false,
    /** 검색으로 채운 책의 도서관 표지. 없으면 null이다. */
    val coverImage: BookCoverImage? = null,
    /** 고른 책의 표지를 더 찾는 중이다. */
    val isCoverSearching: Boolean = false,
    val sameBook: SameBook? = null,
    val canSave: Boolean = false,
    val isSaving: Boolean = false,
    val isDirty: Boolean = false,
    val sheet: BookRegisterSheet? = null,
    val isLeaveDialogShown: Boolean = false,
    /** 남아 있는 내용을 이어서 쓸지 묻는 창 */
    val isDraftDialogShown: Boolean = false,
    val search: BookSearchState = BookSearchState.Idle,
    /** 담은 책 id. 한 번 쓰고 비운다. */
    val addedBookId: String? = null,
)
