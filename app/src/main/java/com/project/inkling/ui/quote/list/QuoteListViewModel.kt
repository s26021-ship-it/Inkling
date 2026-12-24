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
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class QuoteListViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val quoteRepository: QuoteRepository,
    private val currentTime: CurrentTime,
) : ViewModel() {
    private val queryState = TextFieldState(savedStateHandle[KEY_QUERY] ?: "")
    private val toast = MutableStateFlow<QuoteListToast?>(null)

    // 되돌리기를 기다리는 삭제다.
    private var pendingDeletion: PendingQuoteDeletion? = null

    // 화면이 다시 그려지며 같은 삭제나 지난 삭제가 또 넘어와도 토스트를 다시 띄우지 않는다.
    private var lastHandledDeletionId = 0L

    // 삭제 번호(양수)와 겹치지 않게 음수로 센다.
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

    val uiState = combine(content, toast) { shownContent, shownToast ->
        QuoteListUiState(shownContent, shownToast)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, QuoteListUiState())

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

    // 상세에서 넘어온 삭제의 되돌리기 토스트를 띄운다.
    fun onQuoteDeleted(deletion: PendingQuoteDeletion) {
        if (deletion.deletionId <= lastHandledDeletionId) return
        lastHandledDeletionId = deletion.deletionId
        confirmPendingDeletion()
        pendingDeletion = deletion
        toast.value = QuoteListToast(deletion.deletionId, QuoteListToast.Kind.DELETED)
    }

    // 고치기에서 돌아온 것을 알린다. 되돌리기를 기다리는 토스트는 덮지 않는다.
    fun onQuoteEdited() {
        if (pendingDeletion != null) return
        lastEditedToastId -= 1
        toast.value = QuoteListToast(lastEditedToastId, QuoteListToast.Kind.EDITED)
    }

    // 토스트 [toastId]의 삭제를 되돌린다.
    fun undoDeletion(toastId: Long) {
        val deletion = pendingDeletion?.takeIf { it.deletionId == toastId } ?: return
        pendingDeletion = null
        toast.value = null
        viewModelScope.launch {
            // 이미 완전히 지워졌으면 되살릴 것이 없어 조용히 지나간다.
            quoteRepository.restoreQuote(deletion.quoteId)
        }
    }

    // 토스트 [toastId]가 동작 없이 닫혔다.
    fun dismissToast(toastId: Long) {
        if (toast.value?.id != toastId) return
        if (pendingDeletion?.deletionId == toastId) confirmPendingDeletion()
        toast.value = null
    }

    override fun onCleared() {
        confirmPendingDeletion()
    }

    private fun confirmPendingDeletion() {
        pendingDeletion?.let { quoteRepository.confirmDelete(it.quoteId, it.deletionId) }
        pendingDeletion = null
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_SORT = "sort"
        const val KEY_EXPANDED = "expandedGroups"
    }
}
