package com.project.inkling.ui.quote.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * 모은 문장 전체. 고치고 돌아오면 [isEdited]를 true로 넘기고 [onEditedConsumed]를 받아 비운다.
 */
@Composable
fun QuoteListRoute(
    onBack: () -> Unit,
    onQuoteClick: (quoteId: String) -> Unit,
    onCaptureClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEdited: Boolean = false,
    onEditedConsumed: () -> Unit = {},
    viewModel: QuoteListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(isEdited) {
        if (isEdited) {
            viewModel.onQuoteEdited()
            onEditedConsumed()
        }
    }
    QuoteListScreen(
        uiState = uiState,
        onBack = onBack,
        onSortSelect = viewModel::selectSort,
        onExpandGroup = viewModel::expandGroup,
        onClearQuery = viewModel::clearQuery,
        onQuoteClick = onQuoteClick,
        onCaptureClick = onCaptureClick,
        onToastDismiss = viewModel::dismissToast,
        modifier = modifier,
        onLoadMore = viewModel::loadMore,
    )
}
