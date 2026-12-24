package com.project.inkling.ui.quote.edit

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 문장 고치기. [onChooseBook]으로 책 선택을 열고, 고른 책 id를 [selectedBookId]로 받는다.
 * 반영하면 [onSelectedBookConsumed]를 부른다.
 */
@Composable
fun QuoteEditRoute(
    quoteId: String,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onChooseBook: (currentBookId: String) -> Unit,
    modifier: Modifier = Modifier,
    selectedBookId: String? = null,
    onSelectedBookConsumed: () -> Unit = {},
    viewModel: QuoteEditViewModel = koinViewModel(key = "edit:$quoteId") {
        parametersOf(quoteId)
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler { viewModel.requestBack() }
    LaunchedEffect(selectedBookId) {
        if (selectedBookId != null) viewModel.selectBook(selectedBookId, onSelectedBookConsumed)
    }
    LaunchedEffect(uiState.exit) {
        val exit = uiState.exit ?: return@LaunchedEffect
        viewModel.onExitConsumed()
        when (exit) {
            QuoteEditExit.BACK -> onBack()
            QuoteEditExit.SAVED -> onSaved()
        }
    }
    QuoteEditScreen(
        uiState = uiState,
        onBack = viewModel::requestBack,
        onEditQuoteRequest = viewModel::startEditingQuote,
        onChooseBook = onChooseBook,
        onSave = viewModel::save,
        onKeepEditing = viewModel::keepEditing,
        onLeave = viewModel::discardAndLeave,
        modifier = modifier,
    )
}
