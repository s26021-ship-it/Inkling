package com.project.inkling.ui.bookshelf.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BookAddViewModel(
    isSelecting: Boolean,
    savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository,
    private val bookSearchRepository: BookSearchRepository,
) : ViewModel() {
    private val query = savedTextFieldState(savedStateHandle, KEY_QUERY, viewModelScope)
    private val searcher = BookSearcher(
        queryState = query,
        coroutineScope = viewModelScope,
        searchRepository = bookSearchRepository,
        bookRepository = bookRepository,
        savedStateHandle = savedStateHandle,
    )
    private val mutableUiState = MutableStateFlow(
        BookAddUiState(query = query, isSelecting = isSelecting),
    )
    val uiState: StateFlow<BookAddUiState> = mutableUiState.asStateFlow()

    // 고르는 중에는 한 권만 고른다. 추가 중에는 책마다 따로 담는다.
    private var isSelectionStarted = false
    private val savingIds = mutableSetOf<String>()
    private var lastToastId = 0L

    init {
        searcher.start()
        viewModelScope.launch {
            searcher.state.collect { search -> mutableUiState.update { it.copy(search = search) } }
        }
    }

    fun submitSearch() = searcher.submit()

    fun retrySearch() = searcher.retry()

    fun loadMoreResults() = searcher.loadNextPage()

    fun onResultShown(foundBookId: String) = searcher.supplement(foundBookId)

    // 결과의 "추가"나 "선택"을 누르면 책을 담는다. 고르는 중이고 책장에 있으면 그 책을 돌려준다.
    fun onBookAction(foundBookId: String) {
        val results = uiState.value.search as? BookSearchState.Results ?: return
        val found = results.books.firstOrNull { it.id == foundBookId } ?: return
        val isSelecting = uiState.value.isSelecting
        val isBusy = if (isSelecting) isSelectionStarted else foundBookId in savingIds
        if (isBusy) return

        val shelfBookId = found.shelfBookId
        if (shelfBookId != null) {
            if (isSelecting) {
                isSelectionStarted = true
                mutableUiState.update { it.copy(selectedBookId = shelfBookId) }
            }
            return
        }

        if (isSelecting) isSelectionStarted = true else savingIds += found.id
        viewModelScope.launch {
            // 표지를 기다리는 동안 화면이 사라져도 누른 책은 담는다.
            withContext(NonCancellable) {
                val result = bookSearchRepository.supplementWithin(found.result)
                // 이미 담긴 id(AlreadyAdded)도 책장에 있으니 성공이다.
                bookRepository.addBook(result.toNewBook(found.id))
            }
            if (isSelecting) {
                mutableUiState.update { it.copy(selectedBookId = found.id) }
            } else {
                savingIds -= found.id
                mutableUiState.update { it.copy(toastId = ++lastToastId) }
            }
        }
    }

    fun onSelectionConsumed() {
        // 이동이 끝나기 전에 다시 눌리지 않도록 isSelectionStarted는 그대로 둔다.
        mutableUiState.update { it.copy(selectedBookId = null) }
    }

    fun onToastDismissed(toastId: Long) {
        mutableUiState.update {
            if (it.toastId == toastId) it.copy(toastId = null) else it
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
    }
}
