package com.project.inkling.ui.quote.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * 모은 문장 전체. 문장 상세에서 지우고 돌아오면 [pendingDeletion]에 그 삭제를 넘기고,
 * 고치고 돌아오면 [isEdited]를 true로 넘긴다. 처리한 값은 콜백을 받아 비운다.
 */
@Composable
fun QuoteListRoute(
    onBack: () -> Unit,
    onQuoteClick: (quoteId: String) -> Unit,
    onCaptureClick: () -> Unit,
    modifier: Modifier = Modifier,
    pendingDeletion: PendingQuoteDeletion? = null,
    onPendingDeletionConsumed: () -> Unit = {},
    isEdited: Boolean = false,
    onEditedConsumed: () -> Unit = {},
    viewModel: QuoteListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDeletion) {
        if (pendingDeletion != null) {
            viewModel.onQuoteDeleted(pendingDeletion)
            onPendingDeletionConsumed()
        }
    }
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
        onToastAction = viewModel::undoDeletion,
        onToastDismiss = viewModel::dismissToast,
        modifier = modifier,
    )
}
