package com.project.inkling.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.EntryProviderScope
import com.project.inkling.ui.capture.CaptureRoute
import com.project.inkling.ui.capture.UnderlineRoute
import com.project.inkling.ui.quote.save.BookPickerSheet
import com.project.inkling.ui.quote.save.DirectInputRoute
import com.project.inkling.ui.quote.save.QuoteSaveArgs
import com.project.inkling.ui.quote.save.QuoteSaveRoute

/** 촬영, 밑줄 긋기, 문장 저장, 직접 입력. */
internal fun EntryProviderScope<AppKey>.captureEntries(navigator: AppNavigator) {
    screen<AppKey.Capture> { key -> CaptureEntry(key, navigator) }
    screen<AppKey.Underline> { key ->
        UnderlineRoute(
            onBack = { navigator.close(key) },
            onRetake = { navigator.close(key) },
            onSave = { quotes, bookId, page ->
                if (quotes.isNotEmpty()) {
                    navigator.push(key, AppKey.QuoteSave(quotes, bookId, page))
                }
            },
            selectedBookId = key.bookId,
        )
    }
    screen<AppKey.QuoteSave> { key ->
        QuoteSaveRoute(
            args = QuoteSaveArgs(key.quotes, key.bookId, key.page),
            addedBookId = navigator.result(key).pickedBookId,
            onAddedBookConsumed = { navigator.consumePickedBook(key) },
            onBack = { navigator.close(key) },
            onSaved = { bookId, quoteIds -> navigator.finishSave(key, bookId, quoteIds) },
            onAddBook = { navigator.push(key, AppKey.BookAdd(isSelecting = true)) },
        )
    }
    screen<AppKey.DirectInput> { key ->
        DirectInputRoute(
            initialBookId = key.bookId,
            addedBookId = navigator.result(key).pickedBookId,
            onAddedBookConsumed = { navigator.consumePickedBook(key) },
            onClose = { navigator.close(key) },
            onSaved = { bookId, quoteIds -> navigator.finishSave(key, bookId, quoteIds) },
            onAddBook = { navigator.push(key, AppKey.BookAdd(isSelecting = true)) },
            onCamera = { navigator.openCamera(key) },
        )
    }
}

@Composable
private fun CaptureEntry(key: AppKey.Capture, navigator: AppNavigator) {
    // 여기서 고른 책은 밑줄 긋기와 직접 입력에도 넘겨야 이전 책으로 저장하지 않는다.
    val bookId = navigator.result(key).pickedBookId ?: key.bookId
    var showsBookPicker by rememberSaveable { mutableStateOf(false) }
    CaptureRoute(
        onClose = { navigator.close(key) },
        onPageRecognized = { navigator.push(key, AppKey.Underline(bookId)) },
        onChooseBook = { showsBookPicker = true },
        onManualInput = { navigator.push(key, AppKey.DirectInput(bookId)) },
        selectedBookId = bookId,
    )
    if (showsBookPicker) {
        BookPickerSheet(
            selectedBookId = bookId,
            onBookSelected = { navigator.pickBook(key, it) },
            onAddBookClick = { navigator.push(key, AppKey.BookAdd(isSelecting = true)) },
            onDismissRequest = { showsBookPicker = false },
        )
    }
}
