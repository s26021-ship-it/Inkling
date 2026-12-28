package com.project.inkling.ui.quote.save

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.ui.format.toInklingCoverColor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class BookPickerViewModel(
    bookRepository: BookRepository,
) : ViewModel() {
    private val queryState = TextFieldState()

    val uiState: StateFlow<BookPickerUiState> = snapshotFlow { queryState.text.toString() }
        .flatMapLatest { query ->
            combine(
                bookRepository.observeBooks(query = query),
                bookRepository.observeBookCount(),
            ) { books, bookCount ->
                BookPickerUiState(
                    queryState = queryState,
                    isLoading = false,
                    books = books.map { (book, _) ->
                        PickableBookUiState(
                            id = book.id,
                            title = book.title,
                            author = book.author,
                            coverColor = book.coverColor.toInklingCoverColor(),
                            coverImage = book.coverImage,
                        )
                    },
                    hasNoBooks = bookCount == 0,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BookPickerUiState(queryState))

    // 시트를 닫으면 다음에 열 때 전체 목록부터 보이게 한다.
    fun clearQuery() {
        queryState.clearText()
    }
}
