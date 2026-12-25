package com.project.inkling.ui.quote.save

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.ui.component.LargeFontSheetPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.theme.InklingTheme

private val SampleBooks = listOf(
    PickableBookUiState("1", "어린 왕자", "앙투안 드 생텍쥐페리"),
    PickableBookUiState("2", "데미안", "헤르만 헤세"),
    PickableBookUiState("3", "1984", "조지 오웰"),
    PickableBookUiState("4", "변신", "프란츠 카프카"),
)

/** 시트의 창은 Preview에 나오지 않아 본문만 그린다. */
@Composable
private fun BookPickerPreviewContent(uiState: BookPickerUiState) {
    InklingTheme {
        Column(
            Modifier
                .background(InklingTheme.colors.surface.card)
                .padding(horizontal = InklingTheme.spacing.space20),
        ) {
            BookPickerContent(
                uiState = uiState,
                selectedBookId = "1",
                onBookClick = {},
                onAddBookClick = {},
            )
        }
    }
}

@Preview(name = "책 선택", widthDp = 390)
@LargeFontSheetPreview
@Composable
private fun BookPickerPreview() = BookPickerPreviewContent(
    BookPickerUiState(TextFieldState(), isLoading = false, books = SampleBooks),
)

@Preview(name = "책 선택, 책 없음", widthDp = 390)
@LargeFontSheetPreview
@Composable
private fun BookPickerNoBooksPreview() = BookPickerPreviewContent(
    BookPickerUiState(TextFieldState(), isLoading = false, hasNoBooks = true),
)

@Preview(name = "책 선택, 검색 결과 없음", widthDp = 390)
@LargeFontSheetPreview
@Composable
private fun BookPickerNoResultPreview() = BookPickerPreviewContent(
    BookPickerUiState(TextFieldState("없는 책"), isLoading = false),
)

@LargeFontSheetPreview
@Composable
private fun BookPickerLongTitlePreview() = BookPickerPreviewContent(
    BookPickerUiState(
        TextFieldState(),
        isLoading = false,
        books = listOf(SampleBooks.first().copy(title = LongPreviewTitle)),
    ),
)

@LargeFontSheetPreview
@Composable
private fun BookPickerLoadingPreview() =
    BookPickerPreviewContent(BookPickerUiState(TextFieldState()))
