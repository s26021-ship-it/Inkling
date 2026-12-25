package com.project.inkling.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.EntryProviderScope
import com.project.inkling.ui.component.rememberToastDuration
import com.project.inkling.ui.quote.detail.QuoteDetailRoute
import com.project.inkling.ui.quote.edit.QuoteEditRoute
import com.project.inkling.ui.quote.list.PendingQuoteDeletion
import com.project.inkling.ui.quote.list.QuoteListRoute
import com.project.inkling.ui.quote.save.BookPickerSheet

/** 모은 문장, 문장 상세, 문장 고치기. */
internal fun EntryProviderScope<AppKey>.quoteEntries(
    navigator: AppNavigator,
    deletedQuotes: DeletedQuoteViewModel,
) {
    screen<AppKey.QuoteList> { key ->
        val result = navigator.result(key)
        val quoteId = result.deletedQuoteId
        val deletionId = result.deletionId
        QuoteListRoute(
            onBack = { navigator.close(key) },
            onQuoteClick = { navigator.push(key, AppKey.QuoteDetail(it)) },
            onCaptureClick = { navigator.push(key, AppKey.Capture(bookId = null)) },
            pendingDeletion = if (quoteId != null && deletionId != null) {
                PendingQuoteDeletion(quoteId, deletionId)
            } else {
                null
            },
            onPendingDeletionConsumed = { navigator.consumeDeletedQuote(key) },
            isEdited = result.isEdited,
            onEditedConsumed = { navigator.consumeEdited(key) },
        )
    }
    screen<AppKey.QuoteDetail> { key ->
        val undoWindow = rememberToastDuration(hasAction = true)
        QuoteDetailRoute(
            quoteId = key.quoteId,
            onBack = { navigator.close(key) },
            onEditQuote = { navigator.push(key, AppKey.QuoteEdit(it)) },
            onShareQuote = { navigator.push(key, AppKey.Share(it)) },
            onBookClick = { navigator.openBook(key, it) },
            onQuoteClick = { navigator.push(key, AppKey.QuoteDetail(it)) },
            onDeleted = { quoteId, deletionId ->
                if (!navigator.closeDeletedQuote(key, quoteId, deletionId)) {
                    deletedQuotes.onQuoteDeleted(quoteId, deletionId, undoWindow)
                }
            },
            isEdited = navigator.result(key).isEdited,
            onEditedConsumed = { navigator.consumeEdited(key) },
            bodyOverlay = { DeletedQuoteToast(deletedQuotes, it) },
        )
    }
    screen<AppKey.QuoteEdit> { key -> QuoteEditEntry(key, navigator) }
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
