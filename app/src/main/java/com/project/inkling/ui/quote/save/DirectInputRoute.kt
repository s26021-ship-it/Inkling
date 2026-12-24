package com.project.inkling.ui.quote.save

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * 문장을 손으로 적어 저장하는 화면.
 *
 * ViewModel이 쓰던 내용을 들고 있으므로 화면마다(NavEntry마다) ViewModel 저장소를 따로 둬야 한다.
 * "사진으로 인식"은 쓰던 내용이 없으면 바로, 있으면 나가기 확인 창에서 "나가기"를 골랐을 때
 * [onCamera]를 부른다.
 *
 * [onSaved]를 받았을 때와 "나가기"를 고른 뒤 [onCamera]를 받았을 때는 이 화면을 뒤로 가기 목록에서
 * 뺀다. 남겨 두면 저장을 마쳤거나 버리기로 한 내용이 있는 화면으로 돌아온다.
 */
@Composable
fun DirectInputRoute(
    initialBookId: String?,
    addedBookId: String?,
    onAddedBookConsumed: () -> Unit,
    onClose: () -> Unit,
    onSaved: (bookId: String, quoteIds: List<String>) -> Unit,
    onAddBook: () -> Unit,
    onCamera: () -> Unit,
) {
    val args = remember(initialBookId) {
        QuoteSaveArgs(recognizedQuotes = emptyList(), initialBookId = initialBookId)
    }
    QuoteSaveStateHolder(
        args = args,
        addedBookId = addedBookId,
        onAddedBookConsumed = onAddedBookConsumed,
        onClose = onClose,
        onSaved = onSaved,
        onAddBook = onAddBook,
        onCamera = onCamera,
    ) { uiState, onEvent ->
        DirectInputScreen(uiState = uiState, onEvent = onEvent)
    }
}
