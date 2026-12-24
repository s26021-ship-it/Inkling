package com.project.inkling.ui.capture

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/**
 * 밑줄 긋기.
 *
 * @param onSave 담은 순서대로의 문장, 고른 책 id, 인식한 쪽수를 넘긴다. 모르는 것은 null이다.
 * @param selectedBookId 책 선택 시트에서 고른 책. 없으면 마지막에 고른 책을 쓴다.
 */
@Composable
fun UnderlineRoute(
    onBack: () -> Unit,
    onRetake: () -> Unit,
    onSave: (quotes: List<String>, bookId: String?, page: Int?) -> Unit,
    modifier: Modifier = Modifier,
    selectedBookId: String? = null,
    viewModel: UnderlineViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(selectedBookId) {
        viewModel.onBookChosen(selectedBookId)
    }
    // 앱이 꺼졌다 켜져 읽은 글이 없으면 다시 찍는다.
    LaunchedEffect(uiState.isPageMissing) {
        if (uiState.isPageMissing) onRetake()
    }
    fun leave(exit: UnderlineExit) = when (exit) {
        UnderlineExit.BACK -> onBack()
        UnderlineExit.RETAKE -> onRetake()
    }
    fun requestExit(exit: UnderlineExit) {
        if (viewModel.onExitRequested(exit)) leave(exit)
    }
    // 칠한 곳이 없으면 뒤로 가기를 가로채지 않는다.
    BackHandler(enabled = uiState.board.highlights.isNotEmpty()) {
        requestExit(UnderlineExit.BACK)
    }

    UnderlineScreen(
        uiState = uiState,
        actions = UnderlineActions(
            onBack = { requestExit(UnderlineExit.BACK) },
            onRetake = { requestExit(UnderlineExit.RETAKE) },
            onToolSelected = viewModel::onToolSelected,
            onTextTapped = viewModel::onTextTapped,
            onTextDragged = viewModel::onTextDragged,
            onHandleDragged = viewModel::onHandleDragged,
            onSentenceToggled = viewModel::onSentenceToggled,
            onUndo = viewModel::onUndo,
            onQuoteClick = viewModel::onQuoteClick,
            onQuoteRemoved = viewModel::onQuoteRemoved,
            onSave = {
                val selection = viewModel.pickedSelection()
                onSave(selection.quotes, selection.bookId, selection.pageNumber)
            },
            onLeaveDismissed = viewModel::onLeaveDismissed,
            onLeaveConfirmed = { viewModel.onLeaveConfirmed()?.let(::leave) },
        ),
        modifier = modifier,
    )
}
