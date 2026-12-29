package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import com.project.inkling.R
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.component.BookRow
import com.project.inkling.ui.component.BookRowState
import com.project.inkling.ui.component.InklingDivider
import com.project.inkling.ui.component.InklingSearchField
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.format.publicationText
import com.project.inkling.ui.theme.InklingTheme

/** 직접 등록에서 여는 책 검색 시트. 고르면 시트를 닫는다. */
@Composable
internal fun BookSearchSheet(
    query: TextFieldState,
    search: BookSearchState,
    onSearch: () -> Unit,
    onSelect: (foundBookId: String) -> Unit,
    onResultShow: (foundBookId: String) -> Unit,
    onRetry: () -> Unit,
    onResultsEndReach: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    InklingSheet(
        title = stringResource(R.string.book_add_search_sheet_title),
        onDismissRequest = onDismissRequest,
        contentSpacing = InklingTheme.spacing.space16,
        isContentScrollable = false,
    ) { close ->
        BookSearchSheetContent(
            query = query,
            search = search,
            onSearch = onSearch,
            onSelect = { foundBookId ->
                onSelect(foundBookId)
                close()
            },
            onResultShow = onResultShow,
            onRetry = onRetry,
            onResultsEndReach = onResultsEndReach,
        )
    }
}

@Composable
internal fun ColumnScope.BookSearchSheetContent(
    query: TextFieldState,
    search: BookSearchState,
    onSearch: () -> Unit,
    onSelect: (foundBookId: String) -> Unit,
    onResultShow: (foundBookId: String) -> Unit,
    onRetry: () -> Unit,
    onResultsEndReach: () -> Unit,
) {
    InklingSearchField(
        state = query,
        placeholder = stringResource(R.string.book_add_search_placeholder),
        onKeyboardAction = { onSearch() },
    )
    BookSearchResults(
        search = search,
        onSelect = onSelect,
        onResultShow = onResultShow,
        onRetry = onRetry,
        onResultsEndReach = onResultsEndReach,
    )
}

/**
 * 검색 결과 목록(검색 중·결과·안내·실패). 직접 등록 화면과 검색 시트가 같은 목록을 함께 쓴다.
 * 부모 Column은 남은 높이를 주어야 하며, 세로 스크롤 안에 두면 안 된다(목록이 높이를 무한으로 받는다).
 */
@Composable
internal fun ColumnScope.BookSearchResults(
    search: BookSearchState,
    onSelect: (foundBookId: String) -> Unit,
    onResultShow: (foundBookId: String) -> Unit,
    onRetry: () -> Unit,
    onResultsEndReach: () -> Unit,
) {
    val spacing = InklingTheme.spacing
    if (search == BookSearchState.Idle) return

    Spacer(Modifier.height(spacing.space16))

    // 검색 칸이 목록 밖에 있어, 새 검색어의 결과는 맨 위에서 시작하도록 스크롤을 새로 만든다.
    val resultsQuery = (search as? BookSearchState.Results)?.query
    val listState = rememberSaveable(resultsQuery, saver = LazyListState.Saver) { LazyListState() }
    ResultsEndEffect(search, listState, onResultsEndReach)
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false),
        state = listState,
    ) {
        when (search) {
            BookSearchState.Idle -> Unit

            is BookSearchState.Searching -> item(key = KEY_MESSAGE) { SearchingText() }

            is BookSearchState.Results -> {
                itemsIndexed(search.books, key = { _, found -> found.id }) { index, found ->
                    if (index > 0) {
                        Spacer(Modifier.height(spacing.space16))

                        InklingDivider()

                        Spacer(Modifier.height(spacing.space16))
                    }
                    LaunchedEffect(found.id, search.supplementRound) { onResultShow(found.id) }
                    BookRow(
                        title = found.result.title,
                        author = found.result.author,
                        coverColor = null,
                        coverImage = found.result.coverUrl?.let(BookCoverImage::Library),
                        state = BookRowState.Action(
                            label = stringResource(R.string.book_add_action_select),
                            onActionClick = { onSelect(found.id) },
                        ),
                        publication = publicationText(
                            found.result.publisher,
                            found.result.publishYear,
                        ),
                    )
                }
                if (search.failure != null) {
                    item(key = KEY_FAILURE) {
                        SearchFailureNotice(
                            failure = search.failure,
                            onRetryClick = onRetry,
                            modifier = Modifier.padding(top = spacing.space16),
                        )
                    }
                }
                item(key = KEY_ATTRIBUTION) {
                    SearchAttribution(Modifier.padding(top = spacing.space16))
                }
            }

            is BookSearchState.NoResults -> item(key = KEY_MESSAGE) {
                SheetMessage(
                    title = stringResource(R.string.book_add_no_result_title, search.query),
                    description = stringResource(R.string.book_add_no_result_description),
                )
            }

            is BookSearchState.Unavailable -> item(key = KEY_MESSAGE) {
                SheetMessage(
                    title = stringResource(R.string.book_add_unavailable_title),
                    description = stringResource(R.string.book_add_unavailable_description),
                )
            }

            is BookSearchState.Failed -> item(key = KEY_MESSAGE) {
                SheetMessage(
                    title = stringResource(search.failure.titleRes),
                    description = stringResource(R.string.book_add_unavailable_description),
                )
                SearchRetryButton(onRetry)
            }
        }
    }
}

/** 시트 안의 안내 글. 시트에는 직접 등록 버튼 없이 글만 둔다. */
@Composable
private fun SheetMessage(title: String, description: String) {
    SheetText(
        text = title,
        style = InklingTheme.typography.labelMd,
        isPrimary = true,
    )

    Spacer(Modifier.height(InklingTheme.spacing.space4))

    SheetText(text = description, style = InklingTheme.typography.bodySm)
}

@Composable
private fun SheetText(text: String, style: TextStyle, isPrimary: Boolean = false) {
    val textStyle = style.breakingAtSpaces()
    Text(
        text = text,
        modifier = Modifier.snapToLineHeight(textStyle),
        color = if (isPrimary) {
            InklingTheme.colors.text.primary
        } else {
            InklingTheme.colors.text.secondary
        },
        style = textStyle,
    )
}

private const val KEY_ATTRIBUTION = "attribution"
private const val KEY_MESSAGE = "message"
private const val KEY_FAILURE = "failure"
