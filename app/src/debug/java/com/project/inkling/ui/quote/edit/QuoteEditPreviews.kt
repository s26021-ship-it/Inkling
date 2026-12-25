package com.project.inkling.ui.quote.edit

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.theme.InklingTheme

// Figma 107-3403과 같은 내용의 견본이다.
internal object QuoteEditSamples {
    val edit: QuoteEditUiState
        get() = state(text = "새는 알에서 나오려고 투쟁한다.\n알은 세계이다.")

    val blank: QuoteEditUiState
        get() = state(text = "", isEditing = true)

    val leaving: QuoteEditUiState
        get() = edit.copy(isLeaveDialogShown = true)

    private fun state(text: String, isEditing: Boolean = false) = QuoteEditUiState(
        QuoteEditContent.Content(
            textState = TextFieldState(text),
            pageState = TextFieldState("98"),
            thoughtState = TextFieldState(
                "나를 가두던 껍질을 깨야 새로운 내가\n된다는 말. 지금 나한테 필요한 문장.",
            ),
            isEditingQuote = isEditing,
            bookId = "demian",
            bookTitle = "데미안",
            author = "헤르만 헤세",
            coverColor = null,
            canSave = text.isNotBlank(),
        ),
    )
}

@Composable
internal fun QuoteEditSample(uiState: QuoteEditUiState) {
    InklingTheme {
        QuoteEditScreen(uiState, {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "고치기", widthDp = 390, heightDp = 844)
@Preview(name = "고치기 320, 글꼴 200%", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun QuoteEditPreview() = QuoteEditSample(QuoteEditSamples.edit)

@Preview(name = "빈 문장", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteEditBlankPreview() = QuoteEditSample(QuoteEditSamples.blank)

@Preview(name = "나가기 확인", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteEditLeavePreview() = QuoteEditSample(QuoteEditSamples.leaving)

@Preview(name = "불러오는 중", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun QuoteEditLoadingPreview() = QuoteEditSample(QuoteEditUiState())

@LargeFontPreview
@Composable
private fun QuoteEditLongTitlePreview() {
    val content = QuoteEditSamples.edit.content as QuoteEditContent.Content
    val longContent = content.copy(bookTitle = LongPreviewTitle)
    QuoteEditSample(QuoteEditSamples.edit.copy(content = longContent))
}
