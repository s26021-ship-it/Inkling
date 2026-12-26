package com.project.inkling.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import com.project.inkling.ui.component.rememberToastDuration
import com.project.inkling.ui.quote.detail.QuoteDetailRoute
import com.project.inkling.ui.quote.detail.QuoteDetailViewModel
import com.project.inkling.ui.quote.edit.QuoteEditRoute
import com.project.inkling.ui.quote.list.QuoteListRoute
import com.project.inkling.ui.quote.save.BookPickerSheet
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 모은 문장, 문장 상세, 문장 고치기. */
internal fun EntryProviderScope<AppKey>.quoteEntries(
    navigator: AppNavigator,
    deletedQuotes: DeletedQuoteViewModel,
) {
    screen<AppKey.QuoteList> { key ->
        QuoteListRoute(
            onBack = { navigator.close(key) },
            onQuoteClick = { navigator.push(key, AppKey.QuoteDetail(it)) },
            onCaptureClick = { navigator.push(key, AppKey.Capture(bookId = null)) },
            isEdited = isEditedToShow(key, navigator, deletedQuotes),
            onEditedConsumed = { navigator.consumeEdited(key) },
        )
    }
    screen<AppKey.QuoteDetail> { key -> QuoteDetailEntry(key, navigator, deletedQuotes) }
    screen<AppKey.QuoteEdit> { key -> QuoteEditEntry(key, navigator) }
}

@Composable
private fun QuoteDetailEntry(
    key: AppKey.QuoteDetail,
    navigator: AppNavigator,
    deletedQuotes: DeletedQuoteViewModel,
) {
    val viewModel = koinViewModel<QuoteDetailViewModel> { parametersOf(key.quoteId) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val notice by deletedQuotes.notice.collectAsStateWithLifecycle()
    val undoWindow = rememberToastDuration(hasAction = true)
    // 고친 뒤 다른 문장을 지우고 돌아오면 "고쳤어요"가 남아 있어, 되돌리기 토스트와 겹치지 않게 버린다.
    LaunchedEffect(notice, uiState.editedToastId) {
        val editedToastId = uiState.editedToastId
        if (editedToastId != null && deletedQuotes.notice.value != null) {
            viewModel.dismissToast(editedToastId)
        }
    }
    QuoteDetailRoute(
        quoteId = key.quoteId,
        onBack = { navigator.close(key) },
        onEditQuote = { navigator.push(key, AppKey.QuoteEdit(it)) },
        onShareQuote = { navigator.push(key, AppKey.Share(it)) },
        onBookClick = { navigator.openBook(key, it) },
        onQuoteClick = { navigator.push(key, AppKey.QuoteDetail(it)) },
        onDeleted = { quoteId ->
            navigator.close(key)
            deletedQuotes.delete(quoteId, undoWindow)
        },
        isEdited = isEditedToShow(key, navigator, deletedQuotes),
        onEditedConsumed = { navigator.consumeEdited(key) },
        isToastHidden = notice != null,
        bodyOverlay = { DeletedQuoteToast(deletedQuotes, it) },
        viewModel = viewModel,
    )
}

/** "고쳤어요"를 알릴지. 되돌리기 토스트와 겹치지 않게, 삭제를 기다리는 동안에는 알리지 않고 비운다. */
@Composable
private fun isEditedToShow(
    key: AppKey,
    navigator: AppNavigator,
    deletedQuotes: DeletedQuoteViewModel,
): Boolean {
    val notice by deletedQuotes.notice.collectAsStateWithLifecycle()
    val isEdited = navigator.result(key).isEdited
    val isDeletionPending = notice != null
    LaunchedEffect(isEdited, isDeletionPending) {
        if (isEdited && isDeletionPending) navigator.consumeEdited(key)
    }
    return isEdited && !isDeletionPending
}

@Composable
private fun QuoteEditEntry(key: AppKey.QuoteEdit, navigator: AppNavigator) {
    var pickerBookId by rememberSaveable { mutableStateOf<String?>(null) }
    QuoteEditRoute(
        quoteId = key.quoteId,
        onBack = { navigator.close(key) },
        onSaved = { navigator.closeEdited(key) },
        onChooseBook = { pickerBookId = it },
        selectedBookId = navigator.result(key).pickedBookId,
        onSelectedBookConsumed = { navigator.consumePickedBook(key) },
    )
    pickerBookId?.let { bookId ->
        BookPickerSheet(
            selectedBookId = bookId,
            onBookSelected = { navigator.pickBook(key, it) },
            onAddBookClick = { navigator.push(key, AppKey.BookAdd(isSelecting = true)) },
            onDismissRequest = { pickerBookId = null },
        )
    }
}
