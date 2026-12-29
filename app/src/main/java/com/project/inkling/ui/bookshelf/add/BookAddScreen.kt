package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.EmptyStateActionStyle
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingEmptyState
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingSearchField
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Composable
fun BookAddScreen(
    uiState: BookAddUiState,
    onEvent: (BookAddEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
        topBar = {
            InklingTopBar(
                title = stringResource(R.string.book_add_title),
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.book_add_back),
                        onClick = { onEvent(BookAddEvent.Back) },
                    )
                },
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            BookAddList(
                uiState = uiState,
                onEvent = onEvent,
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
            )
            val toastText = stringResource(R.string.book_add_toast_added)
            InklingToastHost(
                toast = uiState.toastId?.let { InklingToastMessage(it, toastText) },
                onAction = {},
                onDismiss = { onEvent(BookAddEvent.ToastDismiss(it.id)) },
                contentPadding = innerPadding,
            )
        }
    }
}

@Composable
private fun BookAddList(
    uiState: BookAddUiState,
    onEvent: (BookAddEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    val search = uiState.search
    val listState = rememberLazyListState()
    ResultsEndEffect(search, listState, onReach = { onEvent(BookAddEvent.ResultsEndReach) })
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .inklingContentWidth(),
        state = listState,
        contentPadding = PaddingValues(
            start = spacing.space20,
            top = spacing.space8,
            end = spacing.space20,
            bottom = spacing.space24,
        ),
    ) {
        item(key = KEY_SEARCH_FIELD) {
            InklingSearchField(
                state = uiState.query,
                placeholder = stringResource(R.string.book_add_search_placeholder),
                onKeyboardAction = { onEvent(BookAddEvent.Search) },
            )
        }
        when (search) {
            BookSearchState.Idle -> item(key = KEY_GUIDE) {
                Spacer(Modifier.height(spacing.space24))

                DirectRegisterGuide(onRegisterClick = { onEvent(BookAddEvent.Register("")) })
            }

            is BookSearchState.Searching -> {
                item(key = KEY_SEARCHING) {
                    SearchingText(Modifier.padding(top = spacing.space16))
                }
                item(key = KEY_GUIDE) {
                    Spacer(Modifier.height(spacing.space24))

                    DirectRegisterGuide(onRegisterClick = { onEvent(BookAddEvent.Register("")) })
                }
            }

            is BookSearchState.Results -> {
                item(key = KEY_COUNT) {
                    val countStyle = InklingTheme.typography.captionMd
                    Text(
                        text = stringResource(
                            if (search.isComplete) {
                                R.string.book_add_result_count
                            } else {
                                R.string.book_add_result_count_at_least
                            },
                            search.books.size.toString(),
                        ),
                        modifier = Modifier
                            .padding(top = spacing.space16, bottom = spacing.space12)
                            .snapToLineHeight(countStyle),
                        color = InklingTheme.colors.text.secondary,
                        style = countStyle,
                    )
                }
                itemsIndexed(search.books, key = { _, found -> found.id }) { index, found ->
                    LaunchedEffect(found.id, search.supplementRound) {
                        onEvent(BookAddEvent.ResultShow(found.id))
                    }
                    FoundBookRow(
                        found = found,
                        hasDivider = index > 0,
                        isSelecting = uiState.isSelecting,
                        onActionClick = { onEvent(BookAddEvent.BookAction(found.id)) },
                        onShelfBookClick = { bookId ->
                            onEvent(BookAddEvent.ShelfBookClick(bookId))
                        },
                    )
                }
                if (search.failure != null) {
                    item(key = KEY_FAILURE) {
                        SearchFailureNotice(
                            failure = search.failure,
                            onRetryClick = { onEvent(BookAddEvent.RetrySearch) },
                            modifier = Modifier.padding(top = spacing.space16),
                        )
                    }
                }
                item(key = KEY_ATTRIBUTION) {
                    SearchAttribution(Modifier.padding(top = spacing.space16))
                }
                item(key = KEY_GUIDE) {
                    Spacer(Modifier.height(spacing.space24))

                    DirectRegisterGuide(onRegisterClick = { onEvent(BookAddEvent.Register("")) })
                }
            }

            is BookSearchState.NoResults -> item(key = KEY_EMPTY) {
                SearchEmptyState(
                    title = stringResource(R.string.book_add_no_result_title, search.query),
                    description = stringResource(R.string.book_add_no_result_description),
                    onRegisterClick = { onEvent(BookAddEvent.Register(search.query)) },
                )
            }

            is BookSearchState.Unavailable -> item(key = KEY_EMPTY) {
                SearchEmptyState(
                    title = stringResource(R.string.book_add_unavailable_title),
                    description = stringResource(R.string.book_add_unavailable_description),
                    onRegisterClick = { onEvent(BookAddEvent.Register(search.query)) },
                )
            }

            is BookSearchState.Failed -> item(key = KEY_EMPTY) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SearchEmptyState(
                        title = stringResource(search.failure.titleRes),
                        description = stringResource(R.string.book_add_unavailable_description),
                        onRegisterClick = { onEvent(BookAddEvent.Register(search.query)) },
                    )
                    SearchRetryButton(
                        onClick = { onEvent(BookAddEvent.RetrySearch) },
                        modifier = Modifier.padding(top = spacing.space12),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyState(title: String, description: String, onRegisterClick: () -> Unit) {
    InklingEmptyState(
        icon = InklingIcons.Search,
        title = title,
        description = description,
        action = InklingButtonAction(
            text = stringResource(R.string.book_add_register),
            onClick = onRegisterClick,
        ),
        // Figma는 검색창 아래 간격 48dp 뒤에 위 여백 48dp를 둔다.
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = InklingTheme.spacing.space48 * 2),
        actionStyle = EmptyStateActionStyle.Secondary,
    )
}

private const val KEY_SEARCH_FIELD = "searchField"
private const val KEY_COUNT = "count"
private const val KEY_GUIDE = "guide"
private const val KEY_EMPTY = "empty"
private const val KEY_SEARCHING = "searching"
private const val KEY_FAILURE = "failure"
private const val KEY_ATTRIBUTION = "attribution"
