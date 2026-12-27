package com.project.inkling.ui.quote.save

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 인식한 문장을 저장하는 화면.
 *
 * ViewModel이 쓰던 내용을 들고 있으므로 화면마다(NavEntry마다) ViewModel 저장소를 따로 둬야 한다.
 * 책 추가 화면에서 돌아올 때는 새 책 id를 [addedBookId]로 넘기고, [onAddedBookConsumed]에서 비운다.
 * [onSaved]를 받으면 이 화면을 뒤로 가기 목록에서 뺀다. 남겨 두면 저장을 마친 화면으로 돌아온다.
 */
@Composable
fun QuoteSaveRoute(
    args: QuoteSaveArgs,
    addedBookId: String?,
    onAddedBookConsumed: () -> Unit,
    onBack: () -> Unit,
    onSaved: (bookId: String, quoteIds: List<String>) -> Unit,
    onAddBook: () -> Unit,
) {
    require(args.recognizedQuotes.isNotEmpty()) { "저장할 문장이 없습니다." }
    QuoteSaveStateHolder(
        args = args,
        addedBookId = addedBookId,
        onAddedBookConsumed = onAddedBookConsumed,
        onClose = onBack,
        onSaved = onSaved,
        onAddBook = onAddBook,
        onCamera = {},
    ) { uiState, onEvent ->
        QuoteSaveScreen(uiState = uiState, onEvent = onEvent)
    }
}

/** 두 화면이 함께 쓰는 연결부. ViewModel, 뒤로 가기, 저장 결과, 책 선택 시트를 맡는다. */
@Composable
internal fun QuoteSaveStateHolder(
    args: QuoteSaveArgs,
    addedBookId: String?,
    onAddedBookConsumed: () -> Unit,
    onClose: () -> Unit,
    onSaved: (bookId: String, quoteIds: List<String>) -> Unit,
    onAddBook: () -> Unit,
    onCamera: () -> Unit,
    screen: @Composable (QuoteSaveUiState, (QuoteSaveEvent) -> Unit) -> Unit,
) {
    val viewModel = koinViewModel<QuoteSaveViewModel> { parametersOf(args) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val currentOnAddedBookConsumed by rememberUpdatedState(onAddedBookConsumed)
    val currentOnSaved by rememberUpdatedState(onSaved)
    val requestClose = {
        // 다이얼로그는 키보드 영역을 비우지 않으므로 먼저 키보드를 내린다.
        focusManager.clearFocus()
        if (viewModel.requestClose()) onClose()
    }

    LaunchedEffect(addedBookId) {
        if (addedBookId != null) {
            viewModel.selectBook(addedBookId)
            currentOnAddedBookConsumed()
        }
    }
    LaunchedEffect(uiState.savedResult) {
        uiState.savedResult?.let { result ->
            viewModel.consumeSavedResult()
            currentOnSaved(result.bookId, result.quoteIds)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.saveDraftNow() }
    // 쓰던 내용이 없으면 가로채지 않아 시스템의 뒤로 가기 미리보기가 그대로 동작한다.
    BackHandler(enabled = uiState.hasUnsavedInput || uiState.isSaving, onBack = requestClose)

    screen(uiState) { event ->
        when (event) {
            QuoteSaveEvent.CloseClick -> requestClose()

            QuoteSaveEvent.BookClick -> {
                focusManager.clearFocus()
                viewModel.openBookPicker()
            }

            QuoteSaveEvent.SaveClick -> {
                focusManager.clearFocus()
                viewModel.save()
            }

            QuoteSaveEvent.CameraClick -> {
                focusManager.clearFocus()
                if (viewModel.requestCamera()) onCamera()
            }

            is QuoteSaveEvent.EditClick -> viewModel.editQuote(event.quoteId)
            is QuoteSaveEvent.RemoveClick -> viewModel.removeQuote(event.quoteId)
            is QuoteSaveEvent.AddThoughtClick -> viewModel.openThought(event.quoteId)
            QuoteSaveEvent.UndoClick -> viewModel.undoRemove()
            is QuoteSaveEvent.ToastDismiss -> viewModel.dismissToast(event.toastId)

            QuoteSaveEvent.LeaveConfirm -> when (viewModel.confirmLeave()) {
                LeaveTarget.CLOSE -> onClose()
                LeaveTarget.CAMERA -> onCamera()
                null -> Unit
            }

            QuoteSaveEvent.LeaveCancel -> viewModel.dismissLeaveDialog()
        }
    }

    if (uiState.showsBookPicker) {
        BookPickerSheet(
            selectedBookId = uiState.selectedBookId,
            onBookSelected = viewModel::selectBook,
            onAddBookClick = onAddBook,
            onDismissRequest = viewModel::closeBookPicker,
        )
    }
    if (uiState.showsDraftDialog) {
        DraftRestoreDialog(
            onContinue = viewModel::continueDraft,
            onStartNew = viewModel::startNewDraft,
        )
    }
}
