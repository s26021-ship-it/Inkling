package com.project.inkling.ui.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.DeleteQuoteResult
import com.project.inkling.data.repository.QuoteRepository
import kotlin.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MoreQuote(val quoteId: String, val text: String)

/** 책 상세의 문장 더보기 시트. 보일 문장을 읽고 삭제를 맡는다. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuoteMoreViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val quoteRepository: QuoteRepository,
) : ViewModel() {
    val shownQuote: StateFlow<MoreQuote?> = savedStateHandle.getStateFlow<String?>(KEY_QUOTE, null)
        .flatMapLatest { quoteId ->
            if (quoteId == null) {
                flowOf(null)
            } else {
                quoteRepository.observeQuote(quoteId)
                    .map { found -> found?.let { MoreQuote(quoteId, it.quote.text) } }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _deleted = MutableStateFlow<DeletedQuoteNotice?>(null)

    // 화면이 다시 그려져도 놓치지 않게 상태로 두고, 받은 쪽이 비운다.
    val deleted: StateFlow<DeletedQuoteNotice?> = _deleted.asStateFlow()

    fun open(quoteId: String) {
        savedStateHandle[KEY_QUOTE] = quoteId
    }

    fun close() {
        savedStateHandle[KEY_QUOTE] = null
    }

    fun delete(quoteId: String, undoWindow: Duration) {
        viewModelScope.launch {
            val deleteResult = quoteRepository.deleteQuote(quoteId, undoWindow)
            if (deleteResult is DeleteQuoteResult.Deleted) {
                _deleted.value = DeletedQuoteNotice(quoteId, deleteResult.deletionId)
            }
        }
    }

    fun onDeletedConsumed() {
        _deleted.value = null
    }

    private companion object {
        const val KEY_QUOTE = "moreQuoteId"
    }
}
