package com.project.inkling.ui.quote.save

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.project.inkling.R
import com.project.inkling.ui.component.BookRow
import com.project.inkling.ui.component.BookRowState
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingEmptyState
import com.project.inkling.ui.component.InklingMenuRow
import com.project.inkling.ui.component.InklingSearchField
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.isShortWindow
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 책 선택 시트의 본문. 시트의 `isContentScrollable`은 false로 두고 목록이 직접 스크롤한다. */
@Composable
internal fun ColumnScope.BookPickerContent(
    uiState: BookPickerUiState,
    selectedBookId: String?,
    onBookClick: (String) -> Unit,
    onAddBookClick: () -> Unit,
) {
    val spacing = InklingTheme.spacing
    val addBookLabel = stringResource(R.string.book_picker_add_book)
    when {
        uiState.isLoading -> Unit

        uiState.hasNoBooks -> Column(Modifier.verticalScroll(rememberScrollState())) {
            InklingEmptyState(
                icon = InklingIcons.Books,
                title = stringResource(R.string.book_picker_empty_title),
                description = stringResource(R.string.book_picker_empty_description),
                action = InklingButtonAction(addBookLabel, onAddBookClick),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        else -> {
            val searchField = @Composable {
                InklingSearchField(
                    state = uiState.queryState,
                    placeholder = stringResource(R.string.book_picker_search_hint),
                    modifier = Modifier
                        .background(InklingTheme.colors.surface.card)
                        .padding(bottom = spacing.space12),
                )
            }
            // 검색창이 목록 밖에 있으면 낮은 창에서 키보드가 올라올 때 눌린다.
            val pinsSearchField = !isShortWindow()
            LazyColumn(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .selectableGroup(),
            ) {
                // 낮은 창에서는 고정하면 결과가 보일 자리가 없어 함께 밀려 올라간다.
                if (pinsSearchField) {
                    stickyHeader(key = SEARCH_KEY) { searchField() }
                } else {
                    item(key = SEARCH_KEY) { searchField() }
                }
                items(uiState.books, key = PickableBookUiState::id) { book ->
                    BookRow(
                        title = book.title,
                        author = book.author,
                        coverColor = book.coverColor,
                        coverImage = book.coverImage,
                        state = BookRowState.Selectable(
                            isSelected = book.id == selectedBookId,
                            onClick = { onBookClick(book.id) },
                        ),
                    )
                }
                if (uiState.books.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.book_picker_no_result),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.space24),
                            color = InklingTheme.colors.text.secondary,
                            style = InklingTheme.typography.bodyMd.breakingAtSpaces(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                item {
                    InklingMenuRow(
                        icon = InklingIcons.Plus,
                        label = addBookLabel,
                        onClick = onAddBookClick,
                        modifier = Modifier.padding(top = spacing.space12),
                    )
                }
            }
        }
    }
}

private const val SEARCH_KEY = "search"
