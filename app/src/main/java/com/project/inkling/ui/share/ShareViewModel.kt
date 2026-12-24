package com.project.inkling.ui.share

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.ui.theme.InklingColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ShareViewModel(
    private val quoteId: String,
    private val exporter: ShareImageExporter,
    quoteRepository: QuoteRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val exportState = MutableStateFlow(ExportState())
    private var exportJob: Job? = null
    private var lastNoticeId = 0L

    private val options = combine(
        savedStateHandle.getStateFlow(KEY_BACKGROUND, DefaultBackgroundArgb),
        savedStateHandle.getStateFlow(KEY_INCLUDE_PAGE, true),
        savedStateHandle.getStateFlow(KEY_INCLUDE_THOUGHT, false),
        savedStateHandle.getStateFlow(KEY_COLOR_PICKER, false),
    ) { background, includesPage, includesThought, isColorPickerOpen ->
        ShareOptions(background, includesPage, includesThought, isColorPickerOpen)
    }

    val uiState: StateFlow<ShareUiState> = combine(
        quoteRepository.observeQuote(quoteId),
        options,
        exportState,
    ) { quoteWithBook, options, export ->
        if (quoteWithBook == null) {
            ShareUiState.NotFound
        } else {
            val (quote, book) = quoteWithBook
            val thought = quote.thought?.takeIf { it.isNotBlank() }
            ShareUiState.Content(
                quote = quote.text,
                bookTitle = book.title,
                author = book.author,
                page = quote.page,
                thought = thought,
                backgroundArgb = options.backgroundArgb,
                // 넣을 것이 없으면 꺼진 모습으로 둔다.
                isPageIncluded = quote.page != null && options.includesPage,
                isThoughtIncluded = thought != null && options.includesThought,
                isColorPickerOpen = options.isColorPickerOpen,
                pendingExport = export.pendingExport,
                pendingShareUri = export.pendingShareUri,
                notice = export.notice,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ShareUiState.Loading,
    )

    fun onBackgroundSelected(color: Color) {
        savedStateHandle[KEY_BACKGROUND] = color.toArgb()
    }

    fun onPageIncludedChange(isIncluded: Boolean) {
        savedStateHandle[KEY_INCLUDE_PAGE] = isIncluded
    }

    fun onThoughtIncludedChange(isIncluded: Boolean) {
        savedStateHandle[KEY_INCLUDE_THOUGHT] = isIncluded
    }

    fun onCustomColorClick() {
        savedStateHandle[KEY_COLOR_PICKER] = true
    }

    fun onColorPickerDismissed() {
        savedStateHandle[KEY_COLOR_PICKER] = false
    }

    fun onSaveClick() = requestExport(ShareExport.SaveImage)

    fun onShareClick() = requestExport(ShareExport.Share)

    // 화면이 카드를 그림으로 뜨면 부른다. 화면이 다시 만들어져 또 불러도 한 번만 처리한다.
    fun onCardCaptured(image: ShareCardImage) {
        val export = exportState.value.pendingExport ?: return
        if (exportJob?.isActive == true) return
        exportJob = viewModelScope.launch {
            when (export) {
                ShareExport.SaveImage -> {
                    val isSaved = exporter.saveToGallery(image)
                    finishExport(
                        notice = if (isSaved) {
                            ShareNotice.IMAGE_SAVED
                        } else {
                            ShareNotice.IMAGE_SAVE_FAILED
                        },
                    )
                }

                ShareExport.Share -> {
                    val shareUri = exporter.createShareUri(image)
                    finishExport(
                        shareUri = shareUri,
                        notice = ShareNotice.SHARE_FAILED.takeIf { shareUri == null },
                    )
                }
            }
        }
    }

    fun onCaptureFailed() {
        val export = exportState.value.pendingExport ?: return
        finishExport(
            notice = when (export) {
                ShareExport.SaveImage -> ShareNotice.IMAGE_SAVE_FAILED
                ShareExport.Share -> ShareNotice.SHARE_FAILED
            },
        )
    }

    fun onShareLaunched(isLaunched: Boolean) {
        exportState.update { it.copy(pendingShareUri = null) }
        if (!isLaunched) finishExport(notice = ShareNotice.SHARE_FAILED)
    }

    fun onNoticeDismissed(noticeId: Long) {
        exportState.update { state ->
            if (state.notice?.id == noticeId) state.copy(notice = null) else state
        }
    }

    // 저장과 공유가 끝나기 전에 다시 눌러도 한 번만 한다.
    private fun requestExport(export: ShareExport) {
        exportState.update { state ->
            if (state.pendingExport != null || state.pendingShareUri != null) {
                state
            } else {
                state.copy(pendingExport = export, notice = null)
            }
        }
    }

    private fun finishExport(@StringRes notice: Int? = null, shareUri: String? = null) {
        val newNotice = notice?.let { ShareNotice(++lastNoticeId, it) }
        exportState.update {
            it.copy(pendingExport = null, pendingShareUri = shareUri, notice = newNotice)
        }
    }

    private data class ShareOptions(
        val backgroundArgb: Int,
        val includesPage: Boolean,
        val includesThought: Boolean,
        val isColorPickerOpen: Boolean,
    )

    private data class ExportState(
        val pendingExport: ShareExport? = null,
        val pendingShareUri: String? = null,
        val notice: ShareNotice? = null,
    )

    private companion object {
        val DefaultBackgroundArgb = InklingColors().card.navy.background.toArgb()
        const val KEY_BACKGROUND = "share_background"
        const val KEY_INCLUDE_PAGE = "share_include_page"
        const val KEY_INCLUDE_THOUGHT = "share_include_thought"
        const val KEY_COLOR_PICKER = "share_color_picker"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
