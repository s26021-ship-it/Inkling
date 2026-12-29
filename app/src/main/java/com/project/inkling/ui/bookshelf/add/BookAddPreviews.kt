package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LargeFontSheetPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.theme.InklingTheme

private val previewDemians = listOf(
    FoundBook(
        id = "1",
        result = BookSearchResult("데미안", "헤르만 헤세", publisher = "민음사", publishYear = 2000),
        shelfBookId = "shelf",
    ),
    FoundBook(
        id = "2",
        result = BookSearchResult("데미안", "헤르만 헤세", publisher = "문학동네", publishYear = 2013),
    ),
    FoundBook(
        id = "3",
        result = BookSearchResult(
            title = "데미안 (영문판)",
            author = "Hermann Hesse",
            publisher = "Penguin",
            publishYear = 2017,
        ),
    ),
)

@Composable
private fun AddPreview(
    query: String,
    search: BookSearchState,
    isSelecting: Boolean = false,
) {
    InklingTheme {
        BookAddScreen(
            uiState = BookAddUiState(
                query = TextFieldState(query),
                isSelecting = isSelecting,
                search = search,
            ),
            onEvent = {},
        )
    }
}

@Preview(name = "책 추가", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookAddResultsPreview() {
    AddPreview("데미안", BookSearchState.Results("데미안", previewDemians))
}

@Preview(name = "책 추가(검색 결과 없음)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookAddNoResultsPreview() {
    AddPreview("달빛 서재", BookSearchState.NoResults("달빛 서재"))
}

@Preview(name = "책 추가(문장 저장 중)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookAddSelectingPreview() {
    AddPreview("데미안", BookSearchState.Results("데미안", previewDemians), isSelecting = true)
}

@Preview(name = "책 추가(처음)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookAddIdlePreview() {
    AddPreview("", BookSearchState.Idle)
}

@Preview(name = "책 추가(검색할 수 없음)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookAddUnavailablePreview() {
    AddPreview("데미안", BookSearchState.Unavailable("데미안"))
}

@Preview(name = "책 추가(검색 중)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookAddSearchingPreview() {
    AddPreview("데미안", BookSearchState.Searching("데미안"))
}

@Preview(name = "책 추가(인터넷 끊김)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookAddOfflinePreview() {
    AddPreview("데미안", BookSearchState.Failed("데미안", BookSearchFailure.OFFLINE))
}

@Preview(name = "책 추가(다음 쪽 실패)", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun BookAddPartialFailurePreview() {
    AddPreview(
        query = "데미안",
        search = BookSearchState.Results(
            query = "데미안",
            books = previewDemians,
            isComplete = false,
            failure = BookSearchFailure.OTHER,
        ),
    )
}

@Preview(name = "책 검색 시트 내용", widthDp = 390, showBackground = true)
@LargeFontSheetPreview
@Composable
private fun BookSearchSheetContentPreview() {
    InklingTheme {
        Column(Modifier.padding(horizontal = InklingTheme.spacing.space20)) {
            BookSearchSheetContent(
                query = TextFieldState("데미안"),
                search = BookSearchState.Results("데미안", previewDemians),
                onSearch = {},
                onSelect = {},
                onResultShow = {},
                onRetry = {},
                onResultsEndReach = {},
            )
        }
    }
}

@LargeFontPreview
@Composable
private fun BookAddLongTitlePreview() {
    val first = previewDemians.first()
    val longBook = first.copy(result = first.result.copy(title = LongPreviewTitle))
    AddPreview("데미안", BookSearchState.Results("데미안", listOf(longBook)))
}

@LargeFontPreview
@Composable
private fun BookAddToastPreview() {
    InklingTheme {
        BookAddScreen(
            uiState = BookAddUiState(
                query = TextFieldState("데미안"),
                search = BookSearchState.Results("데미안", previewDemians),
                toastId = 1,
            ),
            onEvent = {},
        )
    }
}
