package com.project.inkling.ui.quote.save

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
            // 낮은 창에서는 검색창이 목록 밖에 있으면 키보드가 올라올 때 눌린다.
            val pinsSearchField = !isShortWindow()
            // 고정할 때는 아래 간격의 일부를 목록의 첫 항목이 맡는다.
            val searchFieldGap = if (pinsSearchField) spacing.space8 else spacing.space12
            val searchField = @Composable {
                InklingSearchField(
                    state = uiState.queryState,
                    placeholder = stringResource(R.string.book_picker_search_hint),
                    modifier = Modifier.padding(bottom = searchFieldGap),
                )
            }
            val addBookRow = @Composable {
                InklingMenuRow(
                    icon = InklingIcons.Plus,
                    label = addBookLabel,
                    onClick = onAddBookClick,
                    modifier = Modifier.padding(top = spacing.space12),
                )
            }
            // 검색창이 스크롤 목록 안에 있으면 커서를 둘 때 생기는 스크롤이 시트를 키보드 뒤로 끌어내린다.
            if (pinsSearchField) searchField()
            LazyColumn(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .selectableGroup(),
            ) {
                // 첫 항목이 늘 있어야 검색어를 지웠을 때 목록이 남았던 책에 머물지 않고 처음부터 보인다.
                // 낮은 창에서는 고정하면 결과가 보일 자리가 없어 검색창이 이 자리에서 함께 밀려 올라간다.
                item(key = SEARCH_KEY) {
                    if (pinsSearchField) {
                        Spacer(Modifier.height(spacing.space4))
                    } else {
                        searchField()
                    }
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
                if (!pinsSearchField) {
                    item { addBookRow() }
                }
            }
            // 목록을 스크롤하지 않아도 보이게 목록 밖에 둔다. 낮은 창은 자리가 없어 목록과 함께 민다.
            if (pinsSearchField) addBookRow()
        }
    }
}

private const val SEARCH_KEY = "search"
