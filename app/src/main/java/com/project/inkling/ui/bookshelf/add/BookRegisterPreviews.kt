package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.theme.InklingTheme

private fun previewState(
    title: String = "",
    author: String = "",
    publisher: String = "",
) = BookRegisterUiState(
    fields = BookRegisterFields(
        title = TextFieldState(title),
        author = TextFieldState(author),
        publisher = TextFieldState(publisher),
        pageCount = TextFieldState(),
    ),
    searchQuery = TextFieldState(),
    canSave = title.isNotBlank() && author.isNotBlank(),
)

@Composable
private fun RegisterPreview(uiState: BookRegisterUiState) {
    InklingTheme {
        BookRegisterScreen(uiState = uiState, onEvent = {})
    }
}

@Preview(name = "직접 등록", widthDp = 390, heightDp = 1086)
@LargeFontPreview
@Composable
private fun BookRegisterFilledPreview() {
    RegisterPreview(previewState("달빛 서재", "홍길동"))
}

@Preview(name = "직접 등록(빈 값)", widthDp = 390, heightDp = 1086)
@LargeFontPreview
@Composable
private fun BookRegisterEmptyPreview() {
    RegisterPreview(previewState())
}

@Preview(name = "직접 등록(같은 책 있음)", widthDp = 390, heightDp = 1131)
@LargeFontPreview
@Composable
private fun BookRegisterSameBookPreview() {
    RegisterPreview(
        previewState("데미안", "헤르만 헤세").copy(
            sameBook = SameBook(
                bookId = "shelf",
                title = "데미안",
                author = "헤르만 헤세",
                publisher = "민음사",
                coverColor = null,
                quoteCount = 3,
            ),
        ),
    )
}

// 시트와 다이얼로그는 별도 창이라 정지한 Preview에는 뒤 화면만 보인다. 에뮬레이터나 대화형 Preview로 본다.
@Preview(name = "직접 등록(색 직접 고르기 시트)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookRegisterColorSheetPreview() {
    RegisterPreview(previewState("달빛 서재", "홍길동").copy(sheet = BookRegisterSheet.Color))
}

@Preview(name = "직접 등록(나가기 확인)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookRegisterLeaveDialogPreview() {
    RegisterPreview(previewState("달빛 서재", "홍길동").copy(isLeaveDialogShown = true))
}

@Preview(name = "직접 등록(책 검색 시트)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookRegisterSearchSheetPreview() {
    RegisterPreview(previewState().copy(sheet = BookRegisterSheet.Search))
}

@Preview(name = "직접 등록(검색으로 채움)", widthDp = 390, heightDp = 914)
@LargeFontPreview
@Composable
private fun BookRegisterFetchedPreview() {
    RegisterPreview(
        previewState("페스트", "알베르 카뮈", "민음사")
            .copy(coverColor = null, isCoverFetched = true),
    )
}

@LargeFontPreview
@Composable
private fun BookRegisterLongTitlePreview() {
    RegisterPreview(
        previewState(LongPreviewTitle, "홍길동").copy(
            sameBook = SameBook(
                bookId = "shelf",
                title = LongPreviewTitle,
                author = "홍길동",
                publisher = "민음사",
                coverColor = null,
                quoteCount = 3,
            ),
        ),
    )
}

@LargeFontPreview
@Composable
private fun BookRegisterSavingPreview() =
    RegisterPreview(previewState(LongPreviewTitle, "홍길동").copy(isSaving = true))
