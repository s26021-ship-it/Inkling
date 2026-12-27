package com.project.inkling.ui.quote.save

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.QuoteEntryDraft
import com.project.inkling.data.draft.QuoteSaveDraft
import com.project.inkling.data.draft.findSaved
import com.project.inkling.data.draft.isMissing
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 앱을 새로 켰을 때 한 번, 남은 내용을 정리하고 저장하지 않은 문장이 있는지 찾는다. */
class UnsavedQuoteViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val draftStore: DraftStore,
    private val bookRepository: BookRepository,
    private val quoteRepository: QuoteRepository,
) : ViewModel() {
    private val _unsavedQuote = MutableStateFlow<QuoteSaveArgs?>(null)

    /** 이어서 쓸지 물을 문장 저장 화면. 없으면 null이다. */
    val unsavedQuote: StateFlow<QuoteSaveArgs?> = _unsavedQuote.asStateFlow()

    init {
        // 화면 목록과 함께 복원됐으면 이미 답했으므로 다시 묻지 않는다.
        if (savedStateHandle.get<Boolean>(KEY_ANSWERED) != true) {
            viewModelScope.launch { findUnsavedQuote() }
        }
    }

    // 이어서 쓸 화면의 인자를 돌려준다. 연달아 눌러도 한 번만 돌려준다.
    fun continueWriting(): QuoteSaveArgs? {
        val args = _unsavedQuote.value
        markAnswered()
        return args
    }

    fun discard() {
        if (_unsavedQuote.value == null) return
        markAnswered()
        viewModelScope.launch { draftStore.delete(DraftKey.QuoteSave) }
    }

    private suspend fun findUnsavedQuote() {
        draftStore.cleanUp { bookId -> bookRepository.isMissing(bookId) }
        val draft = draftStore.read(DraftKey.QuoteSave)
        when {
            draft == null -> markAnswered()

            // 저장한 직후 앱이 꺼져 남았거나, 문장 없이 손상된 것이다.
            draft.source.quotes.isEmpty() || isSaved(draft) -> {
                draftStore.delete(DraftKey.QuoteSave)
                markAnswered()
            }

            else -> _unsavedQuote.value = QuoteSaveArgs(
                recognizedQuotes = draft.source.quotes,
                initialBookId = draft.source.bookId,
                initialPage = draft.source.page,
            )
        }
    }

    private suspend fun isSaved(draft: QuoteSaveDraft): Boolean =
        quoteRepository.findSaved(draft.quotes.map(QuoteEntryDraft::id)).isNotEmpty()

    private fun markAnswered() {
        savedStateHandle[KEY_ANSWERED] = true
        _unsavedQuote.value = null
    }

    private companion object {
        const val KEY_ANSWERED = "answered"
    }
}
