package com.project.inkling.ui.quote.detail

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 문장 상세. 삭제를 고르면 쓰던 생각을 저장한 뒤 [onDeleted]를 부르며, 받는 쪽이 화면을 닫고 지운다.
 * 고치고 돌아오면 [isEdited]를 true로 넘기고 [onEditedConsumed]를 받아 비운다.
 * 다른 토스트가 [bodyOverlay]에 보이는 동안에는 [isToastHidden]으로 이 화면의 토스트를 바로 치운다.
 */
@Composable
fun QuoteDetailRoute(
    quoteId: String,
    onBack: () -> Unit,
    onEditQuote: (quoteId: String) -> Unit,
    onShareQuote: (quoteId: String) -> Unit,
    onBookClick: (bookId: String) -> Unit,
    onQuoteClick: (quoteId: String) -> Unit,
    onDeleted: (quoteId: String) -> Unit,
    modifier: Modifier = Modifier,
    isEdited: Boolean = false,
    onEditedConsumed: () -> Unit = {},
    isToastHidden: Boolean = false,
    bodyOverlay: @Composable (PaddingValues) -> Unit = {},
    viewModel: QuoteDetailViewModel = koinViewModel(key = "detail:$quoteId") {
        parametersOf(quoteId)
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val content = uiState.content as? QuoteDetailContent.Content
    fun leaveTo(navigate: () -> Unit) {
        viewModel.finishThought()
        navigate()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.saveThought() }
    // 저장할 초안이 없으면 시스템의 뒤로 가기를 가로채지 않는다.
    val hasUnsavedThought by remember(viewModel) {
        derivedStateOf { viewModel.hasUnsavedThought }
    }
    BackHandler(enabled = hasUnsavedThought) { leaveTo(onBack) }
    LaunchedEffect(uiState.exit) {
        when (val exit = uiState.exit) {
            null -> Unit
            QuoteDetailExit.Back -> {
                viewModel.onExitConsumed()
                onBack()
            }

            is QuoteDetailExit.Deleted -> {
                viewModel.onExitConsumed()
                onDeleted(exit.quoteId)
            }
        }
    }
    LaunchedEffect(isEdited) {
        if (isEdited) {
            viewModel.onQuoteEdited()
            onEditedConsumed()
        }
    }

    QuoteDetailScreen(
        uiState = uiState,
        onBack = { leaveTo(onBack) },
        onMoreClick = viewModel::openMore,
        onMoreDismiss = viewModel::closeMore,
        onEditClick = {
            coroutineScope.launch {
                viewModel.finishThoughtAndWait()
                onEditQuote(quoteId)
            }
        },
        onShareClick = { leaveTo { onShareQuote(quoteId) } },
        onCopyClick = {
            val text = content?.text
            if (text != null) {
                coroutineScope.launch {
                    clipboard.setClipEntry(ClipData.newPlainText("", text).toClipEntry())
                }
            }
        },
        onDeleteClick = viewModel::delete,
        onBookClick = { bookId -> leaveTo { onBookClick(bookId) } },
        onQuoteClick = { otherId -> leaveTo { onQuoteClick(otherId) } },
        onThoughtFocusLost = {
            // 화면을 돌려 입력 칸이 사라질 때의 포커스 해제는 입력을 끝낸 것이 아니다.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                viewModel.finishThought()
            }
        },
        onToastDismiss = viewModel::dismissToast,
        modifier = modifier,
        isToastHidden = isToastHidden,
        bodyOverlay = bodyOverlay,
    )
}
