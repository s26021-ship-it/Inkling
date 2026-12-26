package com.project.inkling.ui.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.QuoteRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class MoreQuote(val quoteId: String, val text: String)

/** 책 상세의 문장 더보기 시트. 보일 문장을 읽고 여닫는 상태를 갖는다. */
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

    fun open(quoteId: String) {
        savedStateHandle[KEY_QUOTE] = quoteId
    }

    fun close() {
        savedStateHandle[KEY_QUOTE] = null
    }

    private companion object {
        const val KEY_QUOTE = "moreQuoteId"
    }
}
