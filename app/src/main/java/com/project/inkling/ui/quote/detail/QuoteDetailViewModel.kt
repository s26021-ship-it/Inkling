package com.project.inkling.ui.quote.detail

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.Quote
import com.project.inkling.domain.QuoteWithBook
import com.project.inkling.ui.format.toLocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class QuoteDetailViewModel(
    private val quoteId: String,
    private val quoteRepository: QuoteRepository,
    private val currentTime: CurrentTime,
    private val applicationScope: CoroutineScope,
) : ViewModel() {
    private val _uiState = MutableStateFlow(QuoteDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val thoughtDraft = TextFieldState()

    // 저장해도 입력 칸이 읽기 상자로 바뀌지 않도록, 저장된 생각과 따로 쓰는 중인지를 갖는다.
    private val isWritingThought = MutableStateFlow(false)
    private var savedDraft by mutableStateOf("")
    private var hasSavedDraft by mutableStateOf(false)
    private var saveJob: Job? = null
    private var isDeleting = false
    private var lastEditedToastId = 0L

    init {
        val quoteWithOthers = quoteRepository.observeQuote(quoteId).flatMapLatest { found ->
            if (found == null) {
                flowOf(null)
            } else {
                quoteRepository.observeBookQuotes(found.quote.bookId)
                    .map { bookQuotes -> found to bookQuotes }
            }
        }
        viewModelScope.launch {
            combine(quoteWithOthers, isWritingThought) { found, isWriting -> found to isWriting }
                .collect { (found, isWriting) -> show(found, isWriting) }
        }
    }

    // 지금 저장하면 기록이 바뀌는 초안이 있는지. Compose에서 읽으면 바뀔 때 다시 그려진다.
    val hasUnsavedThought: Boolean
        get() {
            val draft = thoughtDraft.text.toString()
            return draft != savedDraft && (draft.isNotBlank() || hasSavedDraft)
        }

    // 쓰던 생각을 저장한다. 입력 칸은 그대로 둔다(화면이 멈출 때).
    fun saveThought() {
        val draft = thoughtDraft.text.toString()
        if (draft == savedDraft) return
        savedDraft = draft
        isWritingThought.value = true
        val thought = draft.takeIf { it.isNotBlank() }
        // 생각이 없던 문장에 빈 값은 저장하지 않는다. 이번에 저장한 것을 지운 경우만 비운다.
        if (thought == null && !hasSavedDraft) return
        hasSavedDraft = thought != null
        val previousSave = saveJob
        saveJob = applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            previousSave?.join()
            quoteRepository.updateThought(quoteId, thought)
        }
    }

    // 입력을 끝낸다. 저장하고 초안을 비워 옛 초안이 나중의 수정을 덮지 않게 한다.
    fun finishThought() {
        saveThought()
        thoughtDraft.clearText()
        savedDraft = ""
        hasSavedDraft = false
        isWritingThought.value = false
    }

    // 입력을 끝내고 저장이 끝날 때까지 기다린다. 고치기 화면이 저장 전의 옛 생각을 읽지 않게 한다.
    suspend fun finishThoughtAndWait() {
        finishThought()
        saveJob?.join()
    }

    // 더보기 시트를 연다.
    fun openMore() {
        finishThought()
        _uiState.update { it.copy(isMoreOpen = true) }
    }

    fun closeMore() {
        _uiState.update { it.copy(isMoreOpen = false) }
    }

    // 쓰던 생각을 저장한 뒤 화면을 닫고 지우라고 알린다. 삭제와 되돌리기는 이 화면보다 오래 사는 쪽이 맡는다.
    fun delete() {
        if (isDeleting) return
        // 그사이 문장이 사라져도 뒤로 가기로 바꾸지 않게 먼저 표시한다.
        isDeleting = true
        finishThought()
        viewModelScope.launch {
            saveJob?.join()
            _uiState.update { it.copy(exit = QuoteDetailExit.Deleted(quoteId)) }
        }
    }

    // 고치기에서 돌아온 것을 알린다.
    fun onQuoteEdited() {
        lastEditedToastId += 1
        _uiState.update { it.copy(editedToastId = lastEditedToastId) }
    }

    fun dismissToast(toastId: Long) {
        _uiState.update {
            if (it.editedToastId == toastId) it.copy(editedToastId = null) else it
        }
    }

    fun onExitConsumed() {
        isDeleting = false
        _uiState.update { it.copy(exit = null) }
    }

    override fun onCleared() {
        saveThought()
    }

    private fun show(found: Pair<QuoteWithBook, List<Quote>>?, isWriting: Boolean) {
        if (found == null) {
            if (!isDeleting) {
                _uiState.update { it.copy(exit = QuoteDetailExit.Back, isMoreOpen = false) }
            }
            return
        }
        val (quoteWithBook, bookQuotes) = found
        val (quote, book) = quoteWithBook
        val zone = currentTime.zone()
        val savedThought = quote.thought
        val content = QuoteDetailContent.Content(
            text = quote.text,
            page = quote.page,
            underlinedDate = quote.createdAt.toLocalDate(zone),
            bookId = book.id,
            bookTitle = book.title,
            author = book.author,
            coverColor = book.coverColor,
            coverImage = book.coverImage,
            thought = if (!isWriting && savedThought != null) {
                QuoteThoughtState.Read(savedThought, quote.thoughtAt?.toLocalDate(zone))
            } else {
                QuoteThoughtState.Write(thoughtDraft)
            },
            otherQuotes = bookQuotes
                .filter { it.id != quote.id }
                .map { OtherQuote(it.id, it.text, it.page) },
        )
        _uiState.update { shown ->
            // 뒤에 있는 동안 지워졌다가 되돌아온 문장이면 돌아왔을 때 닫지 않는다.
            shown.copy(
                content = content,
                exit = shown.exit.takeUnless { it == QuoteDetailExit.Back },
            )
        }
    }
}
