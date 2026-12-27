package com.project.inkling.ui.quote.list

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.LoadedQuoteGroup
import com.project.inkling.data.repository.QuoteGroupRequest
import com.project.inkling.data.repository.QuoteRepository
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
) : ViewModel() {
    private val queryState = TextFieldState(savedStateHandle[KEY_QUERY] ?: "")
    private val editedToastId = MutableStateFlow<Long?>(null)
    private var lastEditedToastId = 0L

    private val sort = savedStateHandle.getStateFlow(KEY_SORT, QuoteSort.LATEST.name)
        .map(QuoteSort::valueOf)
    private val expandedKeys = savedStateHandle.getStateFlow(KEY_EXPANDED, arrayListOf<String>())
    private val rowLimit = savedStateHandle.getStateFlow(KEY_ROW_LIMIT, PAGE_SIZE)
    private val query = snapshotFlow { queryState.text.toString() }
        .onEach { searched ->
            // 되살아난 화면의 첫 값은 저장된 검색어와 같아 읽던 한도가 남는다.
            if (searched != savedStateHandle.get<String>(KEY_QUERY).orEmpty()) resetRowLimit()
            savedStateHandle[KEY_QUERY] = searched
        }
        .distinctUntilChanged()

    private val requests = combine(query, sort, expandedKeys, rowLimit) { text, order, keys, rows ->
        QuoteGroupRequest(
            query = text,
            sort = order,
            collapsedSize = COLLAPSED_QUOTE_COUNT,
            expandedKeys = keys.toSet(),
            rowLimit = rows,
        )
    }

    // 화면에 보이는 목록을 읽을 때 쓴 한도다.
    private var loadedRowLimit = 0

    private val content = requests
        .flatMapLatest { request ->
            quoteRepository.observeQuoteGroups(request).map { loaded -> request to loaded }
        }
        .map { (request, loaded) ->
            loadedRowLimit = request.rowLimit
            if (loaded.totalCount == 0) {
                QuoteListContent.Empty
            } else {
                QuoteListContent.Content(
                    totalCount = loaded.totalCount,
                    sort = request.sort,
                    queryState = queryState,
                    groups = loaded.groups.map(LoadedQuoteGroup::toQuoteGroup),
                    hasMore = loaded.hasMore,
                )
            }
        }

    val uiState = combine(content, editedToastId, ::QuoteListUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, QuoteListUiState())

    // 정렬을 바꾼다.
    fun selectSort(selectedSort: QuoteSort) {
        if (savedStateHandle.get<String>(KEY_SORT) != selectedSort.name) resetRowLimit()
        savedStateHandle[KEY_SORT] = selectedSort.name
    }

    // 접어 둔 묶음을 모두 보여 준다.
    fun expandGroup(groupKey: String) {
        savedStateHandle[KEY_EXPANDED] = ArrayList(expandedKeys.value + groupKey)
    }

    // 목록의 끝에 가까워졌을 때 문장을 더 읽는다. 읽는 중이거나 남은 문장이 없으면 무시한다.
    fun loadMore() {
        val shownContent = uiState.value.content as? QuoteListContent.Content ?: return
        if (!shownContent.hasMore || loadedRowLimit != rowLimit.value) return
        savedStateHandle[KEY_ROW_LIMIT] = rowLimit.value + PAGE_SIZE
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

    private fun resetRowLimit() {
        savedStateHandle[KEY_ROW_LIMIT] = PAGE_SIZE
    }

    private companion object {
        const val PAGE_SIZE = 60
        const val KEY_QUERY = "query"
        const val KEY_SORT = "sort"
        const val KEY_EXPANDED = "expandedGroups"
        const val KEY_ROW_LIMIT = "rowLimit"
    }
}
