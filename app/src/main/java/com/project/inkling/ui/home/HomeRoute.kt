package com.project.inkling.ui.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeRoute(
    onQuoteClick: (quoteId: String) -> Unit,
    onShareClick: (quoteId: String) -> Unit,
    onProfileClick: () -> Unit,
    onBooksClick: () -> Unit,
    onAllQuotesClick: () -> Unit,
    onCaptureClick: () -> Unit,
    modifier: Modifier = Modifier,
    bodyOverlay: @Composable (PaddingValues) -> Unit = {},
    viewModel: HomeViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        uiState = uiState,
        onOtherQuoteClick = viewModel::onOtherQuoteClick,
        onQuoteClick = onQuoteClick,
        onShareClick = onShareClick,
        onProfileClick = onProfileClick,
        onBooksClick = onBooksClick,
        onAllQuotesClick = onAllQuotesClick,
        onCaptureClick = onCaptureClick,
        modifier = modifier,
        bodyOverlay = bodyOverlay,
    )
}
