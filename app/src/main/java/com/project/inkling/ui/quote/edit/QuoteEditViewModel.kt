package com.project.inkling.ui.quote.edit

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.UpdateQuoteResult
import com.project.inkling.domain.Book
import com.project.inkling.domain.Quote
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class QuoteEditViewModel(
    private val quoteId: String,
    private val savedStateHandle: SavedStateHandle,
    private val quoteRepository: QuoteRepository,
    private val bookRepository: BookRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(QuoteEditUiState())
    val uiState = _uiState.asStateFlow()

    private val textState = TextFieldState()
    private val pageState = TextFieldState()
    private val thoughtState = TextFieldState()

    // 바뀐 내용이 있는지 견줄 저장된 값이다.
    private var original: Quote? = null
    private var isSaving = false
    private var inputJob: Job? = null

    private val loadJob = viewModelScope.launch { load() }

    private suspend fun load() {
        val found = quoteRepository.observeQuote(quoteId).first()
        if (found == null) {
            leave(QuoteEditExit.BACK)
            return
        }
        val (quote, book) = found
        original = quote
        // 프로세스가 다시 만들어졌으면 저장된 값보다 쓰던 값을 먼저 쓴다.
        textState.setTextAndPlaceCursorAtEnd(savedStateHandle[KEY_TEXT] ?: quote.text)
        pageState.setTextAndPlaceCursorAtEnd(
            savedStateHandle[KEY_PAGE] ?: quote.page?.toString().orEmpty(),
        )
        thoughtState.setTextAndPlaceCursorAtEnd(
            savedStateHandle[KEY_THOUGHT] ?: quote.thought.orEmpty(),
        )
        val chosenBook = savedStateHandle.get<String>(KEY_BOOK_ID)
            ?.let { bookRepository.getBook(it) }
            ?: book
        _uiState.update {
            it.copy(
                content = QuoteEditContent.Content(
                    textState = textState,
                    pageState = pageState,
                    thoughtState = thoughtState,
                    isEditingQuote = savedStateHandle[KEY_IS_EDITING] ?: false,
                    bookId = chosenBook.id,
                    bookTitle = chosenBook.title,
                    author = chosenBook.author,
                    coverColor = chosenBook.coverColor,
                    coverImage = chosenBook.coverImage,
                    canSave = textState.text.isNotBlank(),
                ),
            )
        }
        keepInputs()
    }

    private fun keepInputs() {
        inputJob = viewModelScope.launch {
            launch {
                snapshotFlow { textState.text.toString() }.collect { text ->
                    savedStateHandle[KEY_TEXT] = text
                    updateContent { it.copy(canSave = text.isNotBlank() && !isSaving) }
                }
            }
            launch {
                snapshotFlow { pageState.text.toString() }
                    .collect { savedStateHandle[KEY_PAGE] = it }
            }
            launch {
                snapshotFlow { thoughtState.text.toString() }
                    .collect { savedStateHandle[KEY_THOUGHT] = it }
            }
        }
    }

    // 문장을 눌러 고치기 시작한다.
    fun startEditingQuote() {
        savedStateHandle[KEY_IS_EDITING] = true
        updateContent { it.copy(isEditingQuote = true) }
    }

    // 책 선택에서 고른 책을 반영한다. 반영했을 때 [onApplied]를 부른다.
    fun selectBook(bookId: String, onApplied: () -> Unit) {
        viewModelScope.launch {
            loadJob.join()
            val book: Book = bookRepository.getBook(bookId) ?: return@launch
            savedStateHandle[KEY_BOOK_ID] = book.id
            updateContent {
                it.copy(
                    bookId = book.id,
                    bookTitle = book.title,
                    author = book.author,
                    coverColor = book.coverColor,
                    coverImage = book.coverImage,
                )
            }
            onApplied()
        }
    }

    // 고친 내용을 저장한다.
    fun save() {
        val content = _uiState.value.content as? QuoteEditContent.Content ?: return
        if (isSaving || textState.text.isBlank()) return
        isSaving = true
        updateContent { it.copy(canSave = false) }
        val text = textState.text.toString()
        val page = enteredPage()
        val thought = enteredThought()
        viewModelScope.launch {
            val updateResult = quoteRepository.updateQuote(quoteId, content.bookId, text, page, thought)
            when (updateResult) {
                UpdateQuoteResult.Updated -> leave(QuoteEditExit.SAVED)
                UpdateQuoteResult.NotFound -> leave(QuoteEditExit.BACK)
                // 책이 그사이 지워졌다. 쓰던 내용을 두고 다른 책을 고를 수 있게 한다.
                UpdateQuoteResult.BookNotFound -> {
                    isSaving = false
                    updateContent { it.copy(canSave = textState.text.isNotBlank()) }
                }
            }
        }
    }

    // 뒤로 가기. 바뀐 내용이 있으면 먼저 묻는다.
    fun requestBack() {
        if (isSaving) return
        if (hasChanges()) {
            _uiState.update { it.copy(isLeaveDialogShown = true) }
        } else {
            leave(QuoteEditExit.BACK)
        }
    }

    fun keepEditing() {
        _uiState.update { it.copy(isLeaveDialogShown = false) }
    }

    fun discardAndLeave() {
        leave(QuoteEditExit.BACK)
    }

    fun onExitConsumed() {
        _uiState.update { it.copy(exit = null) }
    }

    private fun hasChanges(): Boolean {
        val quote = original ?: return false
        val content = _uiState.value.content as? QuoteEditContent.Content ?: return false
        return textState.text.toString() != quote.text ||
            enteredPage() != quote.page ||
            enteredThought() != quote.thought ||
            content.bookId != quote.bookId
    }

    // "0"은 쪽수가 아니다.
    private fun enteredPage(): Int? = pageState.text.toString().toIntOrNull()?.takeIf { it > 0 }

    private fun enteredThought(): String? = thoughtState.text.toString().takeIf { it.isNotBlank() }

    private fun leave(exit: QuoteEditExit) {
        // 나간 화면의 입력이 다음에 열 때 되살아나지 않게 지운다. 모으기를 먼저 멈춰야 다시 쓰지 않는다.
        inputJob?.cancel()
        SAVED_KEYS.forEach { savedStateHandle.remove<Any>(it) }
        _uiState.update { it.copy(isLeaveDialogShown = false, exit = exit) }
    }

    private fun updateContent(change: (QuoteEditContent.Content) -> QuoteEditContent.Content) {
        _uiState.update { state ->
            val content = state.content as? QuoteEditContent.Content ?: return@update state
            state.copy(content = change(content))
        }
    }

    private companion object {
        const val KEY_TEXT = "text"
        const val KEY_PAGE = "page"
        const val KEY_THOUGHT = "thought"
        const val KEY_BOOK_ID = "bookId"
        const val KEY_IS_EDITING = "isEditingQuote"
        val SAVED_KEYS = listOf(KEY_TEXT, KEY_PAGE, KEY_THOUGHT, KEY_BOOK_ID, KEY_IS_EDITING)
    }
}
