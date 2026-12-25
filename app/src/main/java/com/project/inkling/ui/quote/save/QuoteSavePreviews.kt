package com.project.inkling.ui.quote.save

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.theme.InklingTheme

private const val SAMPLE_QUOTE = "네 장미를 그토록 소중하게 만든 건\n네가 장미에게 들인 시간이야."
private const val SAMPLE_SHORT_QUOTE = "그는 오래도록 창밖을 바라보았다."

private val SampleBook = SelectedBookUiState("sample", "어린 왕자", "앙투안 드 생텍쥐페리")

private fun sampleDraft(
    id: String,
    text: String,
    isEditing: Boolean = false,
    showsThought: Boolean = false,
    thought: String = "",
) = QuoteDraftUiState(
    id = id,
    textState = TextFieldState(text),
    thoughtState = TextFieldState(thought),
    isEditing = isEditing,
    showsThought = showsThought,
)

private fun sampleState(
    quotes: List<QuoteDraftUiState> = listOf(sampleDraft("1", SAMPLE_QUOTE)),
    book: SelectedBookUiState? = SampleBook,
    page: String = "92",
    toast: QuoteSaveToast? = null,
    leaveTarget: LeaveTarget? = null,
) = QuoteSaveUiState(
    quotes = quotes,
    pageState = TextFieldState(page),
    selectedBookId = book?.id,
    selectedBook = book,
    isSaveEnabled = book != null && quotes.all { it.textState.text.isNotBlank() },
    toast = toast,
    leaveTarget = leaveTarget,
)

private fun sampleQuotes() =
    listOf(sampleDraft("1", SAMPLE_SHORT_QUOTE), sampleDraft("2", SAMPLE_QUOTE))

@Composable
private fun QuoteSavePreviewContent(uiState: QuoteSaveUiState) {
    InklingTheme { QuoteSaveScreen(uiState = uiState, onEvent = {}) }
}

@Composable
private fun DirectInputPreviewContent(uiState: QuoteSaveUiState) {
    InklingTheme { DirectInputScreen(uiState = uiState, onEvent = {}) }
}

@Preview(name = "문장 저장", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteSavePreview() = QuoteSavePreviewContent(sampleState())

@Preview(name = "책 고르기 전", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteSaveNoBookPreview() = QuoteSavePreviewContent(sampleState(book = null))

@Preview(name = "여러 문장", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteSaveMultiplePreview() = QuoteSavePreviewContent(sampleState(sampleQuotes()))

@Preview(name = "여러 문장, 고치기와 생각, 토스트", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteSaveEditingPreview() = QuoteSavePreviewContent(
    sampleState(
        quotes = listOf(
            sampleDraft("1", SAMPLE_SHORT_QUOTE, isEditing = true),
            sampleDraft("2", SAMPLE_QUOTE, showsThought = true, thought = "다시 읽고 싶다."),
        ),
        toast = QuoteSaveToast(1, QuoteSaveToastType.QUOTE_REMOVED),
    ),
)

@Preview(name = "직접 입력, 빈 값", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun DirectInputEmptyPreview() = DirectInputPreviewContent(
    sampleState(
        quotes = listOf(sampleDraft("1", "", isEditing = true)),
        book = null,
        page = "",
    ),
)

@Preview(name = "직접 입력", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun DirectInputPreview() = DirectInputPreviewContent(
    sampleState(quotes = listOf(sampleDraft("1", SAMPLE_QUOTE, isEditing = true))),
)

@Preview(name = "나가기 확인", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun LeaveDialogPreview() =
    QuoteSavePreviewContent(sampleState(leaveTarget = LeaveTarget.CLOSE))

@LargeFontPreview
@Composable
private fun QuoteSaveLongTitlePreview() =
    QuoteSavePreviewContent(sampleState(book = SampleBook.copy(title = LongPreviewTitle)))

@LargeFontPreview
@Composable
private fun DirectInputLongTitlePreview() = DirectInputPreviewContent(
    sampleState(
        quotes = listOf(sampleDraft("1", SAMPLE_QUOTE, isEditing = true)),
        book = SampleBook.copy(title = LongPreviewTitle),
    ),
)

@LargeFontPreview
@Composable
private fun QuoteSaveSavingPreview() =
    QuoteSavePreviewContent(sampleState().copy(isSaving = true, isSaveEnabled = false))

@LargeFontPreview
@Composable
private fun QuoteSaveBookMissingPreview() = QuoteSavePreviewContent(
    sampleState(book = null, toast = QuoteSaveToast(1, QuoteSaveToastType.BOOK_MISSING)),
)
