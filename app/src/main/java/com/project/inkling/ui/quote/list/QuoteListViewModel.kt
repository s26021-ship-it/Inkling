package com.project.inkling.ui.quote.list

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.QuoteSort
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class QuoteListViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val quoteRepository: QuoteRepository,
    private val currentTime: CurrentTime,
) : ViewModel() {
    private val queryState = TextFieldState(savedStateHandle[KEY_QUERY] ?: "")
    private val editedToastId = MutableStateFlow<Long?>(null)
    private var lastEditedToastId = 0L

    private val sort = savedStateHandle.getStateFlow(KEY_SORT, QuoteSort.LATEST.name)
        .map(QuoteSort::valueOf)
    private val expandedKeys = savedStateHandle.getStateFlow(KEY_EXPANDED, arrayListOf<String>())
    private val query = snapshotFlow { queryState.text.toString() }
        .onEach { savedStateHandle[KEY_QUERY] = it }
        .distinctUntilChanged()

    private val quotes = combine(query, sort) { searched, order -> searched to order }
        .flatMapLatest { (searched, order) ->
            quoteRepository.observeQuotes(searched, order)
                .map { found -> Triple(searched, order, found) }
        }

    private val content = combine(
        quotes,
        quoteRepository.observeQuoteCount(),
        expandedKeys,
    ) { (searched, order, found), totalCount, expanded ->
        if (totalCount == 0) {
            QuoteListContent.Empty
        } else {
            QuoteListContent.Content(
                totalCount = totalCount,
                sort = order,
                queryState = queryState,
                groups = groupQuotes(
                    quotes = found,
                    sort = order,
                    zone = currentTime.zone(),
                    expandedKeys = expanded.toSet(),
                    isSearching = searched.isNotBlank(),
                ),
            )
        }
    }

    val uiState = combine(content, editedToastId, ::QuoteListUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, QuoteListUiState())

    // 정렬을 바꾼다.
    fun selectSort(selectedSort: QuoteSort) {
        savedStateHandle[KEY_SORT] = selectedSort.name
    }

    // 접어 둔 묶음을 모두 보여 준다.
    fun expandGroup(groupKey: String) {
        savedStateHandle[KEY_EXPANDED] = ArrayList(expandedKeys.value + groupKey)
    }

    // 검색어를 지운다.
    fun clearQuery() {
        queryState.clearText()
    }

    // 고치기에서 돌아온 것을 알린다.
    fun onQuoteEdited() {
        lastEditedToastId += 1
        editedToastId.value = lastEditedToastId
    }

    fun dismissToast(toastId: Long) {
        if (editedToastId.value == toastId) editedToastId.value = null
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_SORT = "sort"
        const val KEY_EXPANDED = "expandedGroups"
    }
}
