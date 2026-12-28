package com.project.inkling.ui.bookshelf.list

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.domain.BookSort
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.ReadingStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class BookListItem(
    val id: String,
    val title: String,
    val author: String,
    val coverColor: CoverColor?,
    val rating: Int?,
    val status: ReadingStatus,
    val quoteCount: Int,
    val coverImage: BookCoverImage? = null,
)

sealed interface BookListUiState {
    data object Loading : BookListUiState

    /** 책장에 책이 한 권도 없다. */
    data object Empty : BookListUiState

    /** [books]가 비어 있으면 검색어나 상태에 맞는 책이 없는 것이다. */
    data class Content(
        val bookCount: Int,
        val query: TextFieldState,
        val statusFilter: ReadingStatus?,
        val sort: BookSort,
        val isSortSheetVisible: Boolean,
        val books: List<BookListItem>,
    ) : BookListUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class BookListViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository,
) : ViewModel() {
    private val query = TextFieldState(savedStateHandle[KEY_QUERY] ?: "")
    private val queryText = savedStateHandle.getStateFlow(KEY_QUERY, "")
    private val statusName = savedStateHandle.getStateFlow(KEY_STATUS, "")
    private val sortName = savedStateHandle.getStateFlow(KEY_SORT, DEFAULT_SORT.name)
    private val isSortSheetVisible = savedStateHandle.getStateFlow(KEY_SORT_SHEET, false)

    private val filteredBooks = combine(queryText, statusName, sortName) { text, status, sort ->
        Triple(text, status.toStatusFilter(), BookSort.valueOf(sort))
    }.flatMapLatest { (text, status, sort) ->
        bookRepository.observeBooks(text, status, sort).map { books ->
            FilteredBooks(
                status = status,
                sort = sort,
                books = books.map { (book, quoteCount) ->
                    BookListItem(
                        id = book.id,
                        title = book.title,
                        author = book.author,
                        coverColor = book.coverColor,
                        coverImage = book.coverImage,
                        rating = book.rating,
                        status = book.status,
                        quoteCount = quoteCount,
                    )
                },
            )
        }
    }

    val uiState: StateFlow<BookListUiState> = combine(
        bookRepository.observeBookCount(),
        filteredBooks,
        isSortSheetVisible,
    ) { bookCount, filtered, showsSortSheet ->
        if (bookCount == 0) {
            BookListUiState.Empty
        } else {
            BookListUiState.Content(
                bookCount = bookCount,
                query = query,
                statusFilter = filtered.status,
                sort = filtered.sort,
                isSortSheetVisible = showsSortSheet,
                books = filtered.books,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = BookListUiState.Loading,
    )

    init {
        viewModelScope.launch {
            snapshotFlow { query.text.toString() }.collect { text ->
                savedStateHandle[KEY_QUERY] = text
            }
        }
    }

    // 상태 칩을 골라 목록을 거른다. null은 전체다.
    fun onStatusFilterSelected(status: ReadingStatus?) {
        savedStateHandle[KEY_STATUS] = status?.name.orEmpty()
    }

    // 검색어와 상태 칩을 풀어 전체 책을 보여 준다. 정렬은 그대로 둔다.
    fun onShowAllClick() {
        query.clearText()
        // 검색어 저장은 한 박자 늦으므로, 이전 검색어로 거른 목록이 끼어들지 않게 직접 비운다.
        savedStateHandle[KEY_QUERY] = ""
        savedStateHandle[KEY_STATUS] = ""
    }

    // 정렬 시트를 연다.
    fun onSortClick() {
        savedStateHandle[KEY_SORT_SHEET] = true
    }

    // 정렬 방법을 바꾼다.
    fun onSortSelected(sort: BookSort) {
        savedStateHandle[KEY_SORT] = sort.name
    }

    // 정렬 시트가 다 내려간 뒤 상태를 지운다.
    fun onSortSheetDismissed() {
        savedStateHandle[KEY_SORT_SHEET] = false
    }

    private fun String.toStatusFilter(): ReadingStatus? =
        takeIf { it.isNotEmpty() }?.let(ReadingStatus::valueOf)

    private data class FilteredBooks(
        val status: ReadingStatus?,
        val sort: BookSort,
        val books: List<BookListItem>,
    )

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_STATUS = "status"
        const val KEY_SORT = "sort"
        const val KEY_SORT_SHEET = "sortSheet"
        const val STOP_TIMEOUT_MILLIS = 5_000L
        val DEFAULT_SORT = BookSort.RATING_HIGH
    }
}
