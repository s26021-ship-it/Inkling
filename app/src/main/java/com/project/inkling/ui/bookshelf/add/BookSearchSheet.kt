package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import com.project.inkling.R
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
        )
    }
}

@Composable
internal fun ColumnScope.BookSearchSheetContent(
    query: TextFieldState,
    search: BookSearchState,
    onSearch: () -> Unit,
    onSelect: (foundBookId: String) -> Unit,
) {
    val spacing = InklingTheme.spacing
    InklingSearchField(
        state = query,
        placeholder = stringResource(R.string.book_add_search_placeholder),
        onKeyboardAction = { onSearch() },
    )
    if (search == BookSearchState.Idle) return

    Spacer(Modifier.height(spacing.space16))

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false),
    ) {
        when (search) {
            BookSearchState.Idle -> Unit

            is BookSearchState.Results -> {
                itemsIndexed(search.books, key = { _, found -> found.id }) { index, found ->
                    if (index > 0) {
                        Spacer(Modifier.height(spacing.space16))

                        InklingDivider()

                        Spacer(Modifier.height(spacing.space16))
                    }
                    BookRow(
                        title = found.result.title,
                        author = found.result.author,
                        coverColor = null,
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
                item(key = KEY_ATTRIBUTION) {
                    Spacer(Modifier.height(spacing.space16))

                    SheetText(
                        text = stringResource(R.string.book_add_attribution),
                        style = InklingTheme.typography.captionMd,
                    )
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
