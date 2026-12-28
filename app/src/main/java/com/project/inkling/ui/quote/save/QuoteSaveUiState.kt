package com.project.inkling.ui.quote.save

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.theme.InklingCoverColor

/** 문장 저장 화면에 들어올 때 받는 값. [recognizedQuotes]가 비어 있으면 직접 입력이다. */
data class QuoteSaveArgs(
    val recognizedQuotes: List<String>,
    val initialBookId: String? = null,
    val initialPage: Int? = null,
) {
    // 문장 본문은 로그에 남을 수 있는 문자열에 넣지 않는다.
    override fun toString() =
        "QuoteSaveArgs(initialBookId=$initialBookId, initialPage=$initialPage)"
}

@Immutable
data class QuoteSaveUiState(
    val quotes: List<QuoteDraftUiState>,
    val pageState: TextFieldState,
    val selectedBookId: String? = null,
    val selectedBook: SelectedBookUiState? = null,
    val hasUnsavedInput: Boolean = false,
    val isSaving: Boolean = false,
    val isSaveEnabled: Boolean = false,
    val toast: QuoteSaveToast? = null,
    val showsBookPicker: Boolean = false,
    // 값이 있으면 나가기 확인 창을 띄운다.
    val leaveTarget: LeaveTarget? = null,
    // 저장 결과는 화면이 한 번 받아 간 뒤 비운다.
    val savedResult: QuoteSaveResult? = null,
    // 남은 내용이 있는지 확인하고 이어서 쓸지 정했다.
    val isDraftDecided: Boolean = true,
    val showsDraftDialog: Boolean = false,
)

@Immutable
data class QuoteDraftUiState(
    val id: String,
    val textState: TextFieldState,
    val thoughtState: TextFieldState,
    val isEditing: Boolean = false,
    val showsThought: Boolean = false,
)

@Immutable
data class SelectedBookUiState(
    val id: String,
    val title: String,
    val author: String,
    val coverColor: InklingCoverColor? = null,
    val coverImage: BookCoverImage? = null,
)

data class QuoteSaveResult(val bookId: String, val quoteIds: List<String>)

/** [id]가 다르면 같은 종류라도 새 토스트다. */
data class QuoteSaveToast(val id: Long, val type: QuoteSaveToastType)

enum class QuoteSaveToastType { QUOTE_REMOVED, BOOK_MISSING }

/** 나가기 확인 창에서 "나가기"를 고르면 갈 곳. */
enum class LeaveTarget { CLOSE, CAMERA }

sealed interface QuoteSaveEvent {
    data object CloseClick : QuoteSaveEvent

    data object BookClick : QuoteSaveEvent

    data object SaveClick : QuoteSaveEvent

    data object CameraClick : QuoteSaveEvent

    data class EditClick(val quoteId: String) : QuoteSaveEvent

    data class RemoveClick(val quoteId: String) : QuoteSaveEvent

    data class AddThoughtClick(val quoteId: String) : QuoteSaveEvent

    data object UndoClick : QuoteSaveEvent

    data class ToastDismiss(val toastId: Long) : QuoteSaveEvent

    data object LeaveConfirm : QuoteSaveEvent

    data object LeaveCancel : QuoteSaveEvent
}
