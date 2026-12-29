package com.project.inkling.ui.bookshelf.add

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 책 추가 화면. 이동은 콜백으로만 한다.
 *
 * 화면 이동 연결(#18): [viewModel]은 화면 항목(back stack entry)마다 새로 만들어야 한다.
 * 더 넓은 범위에서 다시 쓰면 [isSelecting]이 처음 값으로 남는다.
 *
 * @param isSelecting 문장 저장 중에 책을 고르러 왔는지. 고르면 [onBookSelected]를 부른다.
 * @param onRegisterClick 직접 등록으로 간다. 검색 결과가 없을 때는 검색어를 제목으로 넘긴다.
 */
@Composable
fun BookAddRoute(
    isSelecting: Boolean,
    onBack: () -> Unit,
    onOpenBook: (bookId: String) -> Unit,
    onBookSelected: (bookId: String) -> Unit,
    onRegisterClick: (initialTitle: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BookAddViewModel = koinViewModel { parametersOf(isSelecting) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBookSelected by rememberUpdatedState(onBookSelected)

    LaunchedEffect(uiState.selectedBookId) {
        val selectedBookId = uiState.selectedBookId ?: return@LaunchedEffect
        viewModel.onSelectionConsumed()
        currentOnBookSelected(selectedBookId)
    }

    BookAddScreen(
        uiState = uiState,
        onEvent = { event ->
            when (event) {
                BookAddEvent.Back -> onBack()
                BookAddEvent.Search -> viewModel.submitSearch()
                BookAddEvent.RetrySearch -> viewModel.retrySearch()
                BookAddEvent.ResultsEndReach -> viewModel.loadMoreResults()
                is BookAddEvent.ResultShow -> viewModel.onResultShown(event.foundBookId)
                is BookAddEvent.BookAction -> viewModel.onBookAction(event.foundBookId)
                is BookAddEvent.ShelfBookClick -> onOpenBook(event.bookId)
                is BookAddEvent.Register -> onRegisterClick(event.initialTitle)
                is BookAddEvent.ToastDismiss -> viewModel.onToastDismissed(event.toastId)
            }
        },
        modifier = modifier,
    )
}
