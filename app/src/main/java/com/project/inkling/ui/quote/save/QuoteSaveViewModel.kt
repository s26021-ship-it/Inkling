package com.project.inkling.ui.quote.save

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.draft.DraftKeeper
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.QuoteEntryDraft
import com.project.inkling.data.draft.QuoteSaveDraft
import com.project.inkling.data.draft.QuoteSaveSource
import com.project.inkling.data.draft.findSaved
import com.project.inkling.data.draft.isMissing
import com.project.inkling.data.repository.AddQuotesResult
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.Book
import com.project.inkling.domain.NewQuote
import com.project.inkling.domain.Quote
import com.project.inkling.ui.format.toInklingCoverColor
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 문장 저장과 직접 입력이 함께 쓴다. 쓰던 내용과 미리 정한 문장 id를 들고 있으므로,
 * 화면마다(NavEntry마다) 따로 만들어야 한다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuoteSaveViewModel(
    private val args: QuoteSaveArgs,
    private val savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository,
    private val quoteRepository: QuoteRepository,
    private val settingsRepository: SettingsRepository,
    draftStore: DraftStore,
) : ViewModel() {
    private val isDirectInput = args.recognizedQuotes.isEmpty()
    private val pageState = TextFieldState(
        args.initialPage?.takeIf { it > 0 }?.toString().orEmpty(),
    )

    // 시스템이 화면을 다시 만들어도 같은 문장으로 알아보도록 id를 남긴다.
    private var quoteIds: List<String>
        get() = savedStateHandle.get<ArrayList<String>>(KEY_QUOTE_IDS).orEmpty()
        set(ids) {
            savedStateHandle[KEY_QUOTE_IDS] = ArrayList(ids)
        }
    private val screenState = MutableStateFlow(
        ScreenState(
            drafts = args.recognizedQuotes.ifEmpty { listOf("") }.mapIndexed { index, quote ->
                QuoteDraft(
                    id = quoteIds.getOrNull(index) ?: UUID.randomUUID().toString(),
                    textState = TextFieldState(quote),
                    thoughtState = TextFieldState(),
                )
            },
        ),
    )
    private var lastToastId = 0L
    private val source = QuoteSaveSource(
        quotes = args.recognizedQuotes,
        bookId = args.initialBookId,
        page = args.initialPage,
    )
    private val draftKeeper = DraftKeeper(
        draftStore = draftStore,
        key = if (isDirectInput) DraftKey.DirectInput else DraftKey.QuoteSave,
        savedStateHandle = savedStateHandle,
        currentDraft = ::currentDraft,
    )

    private val selectedBook: Flow<Book?> = screenState
        .map { state -> state.selectedBookId }
        .distinctUntilChanged()
        .flatMapLatest { bookId ->
            if (bookId == null) {
                flowOf(null)
            } else {
                bookRepository.observeBook(bookId).onEach { book ->
                    if (book == null) deselectBook(bookId)
                }
            }
        }

    private val inputSummary: Flow<InputSummary> = screenState
        .map { state -> state.drafts }
        .distinctUntilChanged()
        .flatMapLatest { drafts -> snapshotFlow { summarize(drafts) } }

    val uiState: StateFlow<QuoteSaveUiState> =
        combine(screenState, selectedBook, inputSummary, ::toUiState).stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = toUiState(screenState.value, null, summarize(screenState.value.drafts)),
        )

    init {
        if (quoteIds.isEmpty()) quoteIds = screenState.value.drafts.map(QuoteDraft::id)
        viewModelScope.launch {
            selectInitialBook()
            loadDraft()
        }
    }

    private suspend fun selectInitialBook() {
        val lastBookId = settingsRepository.observeSettings().first().lastSelectedBookId
        val bookId = listOfNotNull(args.initialBookId, lastBookId)
            .firstOrNull { candidate -> bookRepository.getBook(candidate) != null }
        // 읽는 동안 사용자가 고른 책은 덮지 않는다.
        screenState.update { state ->
            if (state.selectedBookId == null) state.copy(selectedBookId = bookId) else state
        }
    }

    private suspend fun loadDraft() {
        if (draftKeeper.wasDecided) {
            val ownIds = quoteIds
            val savedQuotes = quoteRepository.findSaved(ownIds)
            if (savedQuotes.isNotEmpty()) {
                finishSaved(savedQuotes)
            } else {
                val ownDraft = draftKeeper.readOwn { draft ->
                    ownIds.containsAll(draft.quotes.map(QuoteEntryDraft::id))
                }
                startWriting(ownDraft)
            }
            return
        }
        val draft = draftKeeper.read()?.takeIf { isRecoverable(it) }
        if (draft != null && isDirectInput) {
            screenState.update { it.copy(askedDraft = draft, leaveTarget = null) }
        } else {
            // 문장 저장은 앱을 켤 때 이미 물었으므로 묻지 않고 이어서 쓴다.
            startWriting(draft)
        }
    }

    // 저장한 직후 시스템이 화면을 정리했다. 다시 저장하지 않고 저장을 마친 것으로 처리한다.
    private fun finishSaved(savedQuotes: List<Quote>) {
        draftKeeper.discard()
        val result = QuoteSaveResult(savedQuotes.first().bookId, savedQuotes.map(Quote::id))
        screenState.update { it.copy(isSaving = true, savedResult = result) }
    }

    private suspend fun isRecoverable(draft: QuoteSaveDraft): Boolean {
        val isFromSameQuotes = isDirectInput || draft.source == source
        return isFromSameQuotes &&
            quoteRepository.findSaved(draft.quotes.map(QuoteEntryDraft::id)).isEmpty() &&
            draft.bookId?.let { bookId -> bookRepository.isMissing(bookId) } != true
    }

    // [draft]가 있으면 화면에 채우고, 이때부터 쓰는 내용을 저장한다.
    private suspend fun startWriting(draft: QuoteSaveDraft?) {
        if (draft != null) restore(draft)
        draftKeeper.start()
        screenState.update { it.copy(isDraftDecided = true) }
        draftKeeper.keepSaving(
            screenState
                .map { state -> state.drafts to state.selectedBookId }
                .distinctUntilChanged()
                .flatMapLatest { snapshotFlow { currentDraft() } },
        )
    }

    private suspend fun restore(draft: QuoteSaveDraft) {
        val draftBookId = draft.bookId?.takeUnless { bookId -> bookRepository.isMissing(bookId) }
        quoteIds = draft.quotes.map(QuoteEntryDraft::id)
        pageState.setTextAndPlaceCursorAtEnd(draft.page)
        val restoredDrafts = draft.quotes.map { quote ->
            QuoteDraft(
                id = quote.id,
                textState = TextFieldState(quote.text),
                thoughtState = TextFieldState(quote.thought),
            )
        }
        screenState.update { state ->
            state.copy(
                drafts = restoredDrafts,
                selectedBookId = when {
                    state.isBookPicked -> state.selectedBookId
                    // 같은 화면으로 돌아왔으면 지워진 책 대신 다른 책을 고르지 않는다.
                    draftKeeper.wasDecided -> draftBookId
                    else -> draftBookId ?: state.selectedBookId
                },
            )
        }
    }

    private fun currentDraft(): QuoteSaveDraft? {
        val state = screenState.value
        if (!hasWrittenText(state.drafts)) return null
        return QuoteSaveDraft(
            source = source,
            quotes = state.drafts.map { draft ->
                QuoteEntryDraft(
                    id = draft.id,
                    text = draft.textState.text.toString(),
                    thought = draft.thoughtState.text.toString(),
                )
            },
            page = pageState.text.toString(),
            bookId = state.selectedBookId,
        )
    }

    // 쓰던 내용을 화면에 채우고 이어서 쓴다.
    fun continueDraft() = answerDraft { draft -> draft }

    // 쓰던 내용을 지우고 새로 쓴다.
    fun startNewDraft() = answerDraft { null }

    private fun answerDraft(choose: (QuoteSaveDraft) -> QuoteSaveDraft?) {
        val askedDraft = screenState.value.askedDraft ?: return
        screenState.update { it.copy(askedDraft = null) }
        viewModelScope.launch { startWriting(choose(askedDraft)) }
    }

    // 앱이 가려지면 곧 종료될 수 있어 마지막 내용을 바로 저장한다.
    fun saveDraftNow() = draftKeeper.saveNow()

    override fun onCleared() = draftKeeper.release()

    // 시트에서 골랐거나 새로 추가하고 돌아온 책을 담을 책으로 정한다.
    fun selectBook(bookId: String) {
        screenState.update { state -> state.copy(selectedBookId = bookId, isBookPicked = true) }
        viewModelScope.launch { settingsRepository.setLastSelectedBook(bookId) }
    }

    fun openBookPicker() {
        screenState.update { state -> state.copy(showsBookPicker = true) }
    }

    fun closeBookPicker() {
        screenState.update { state -> state.copy(showsBookPicker = false) }
    }

    fun editQuote(quoteId: String) {
        screenState.update { state -> state.copy(editingQuoteId = quoteId) }
    }

    fun openThought(quoteId: String) {
        screenState.update { state ->
            state.copy(openedThoughtIds = state.openedThoughtIds + quoteId)
        }
    }

    // 마지막 한 문장은 빼지 않는다. 연달아 빼면 마지막에 뺀 것만 되돌릴 수 있다.
    fun removeQuote(quoteId: String) {
        val toastId = ++lastToastId
        screenState.update { state ->
            val index = state.drafts.indexOfFirst { draft -> draft.id == quoteId }
            if (index < 0 || state.drafts.size == 1 || state.isSaving) {
                state
            } else {
                state.copy(
                    drafts = state.drafts - state.drafts[index],
                    removedDraft = RemovedDraft(state.drafts[index], index),
                    toast = QuoteSaveToast(toastId, QuoteSaveToastType.QUOTE_REMOVED),
                )
            }
        }
    }

    fun undoRemove() {
        screenState.update { state ->
            val removed = state.removedDraft
            if (removed == null || state.isSaving) {
                state
            } else {
                val restored = state.drafts.toMutableList().apply {
                    add(removed.index.coerceAtMost(size), removed.draft)
                }
                // 한 문장일 때 쓴 생각은 여러 문장에서 다 지워도 칸이 남아야 한다.
                val writtenThoughtIds = restored
                    .filter { draft -> draft.thoughtState.text.isNotEmpty() }
                    .map { draft -> draft.id }
                state.copy(
                    drafts = restored,
                    openedThoughtIds = state.openedThoughtIds + writtenThoughtIds,
                    removedDraft = null,
                    toast = null,
                )
            }
        }
    }

    fun dismissToast(toastId: Long) {
        screenState.update { state ->
            if (state.toast?.id == toastId) {
                state.copy(toast = null, removedDraft = null)
            } else {
                state
            }
        }
    }

    // 바로 닫아도 되면 true다. 쓰던 내용이 있으면 확인 창을 띄우고, 저장 중이거나 저장한 뒤에는 막는다.
    fun requestClose(): Boolean = requestLeave(LeaveTarget.CLOSE)

    // 바로 촬영으로 가도 되면 true다. 조건은 닫기와 같다.
    fun requestCamera(): Boolean = requestLeave(LeaveTarget.CAMERA)

    private fun requestLeave(target: LeaveTarget): Boolean {
        val state = screenState.value
        if (state.isSaving || state.askedDraft != null) return false
        if (!summarize(state.drafts).hasUnsavedInput) {
            draftKeeper.leave()
            return true
        }
        screenState.update { it.copy(leaveTarget = target) }
        return false
    }

    fun dismissLeaveDialog() {
        screenState.update { state -> state.copy(leaveTarget = null) }
    }

    // 확인 창을 닫고 가려던 곳을 돌려준다. 창이 없으면 null이다.
    fun confirmLeave(): LeaveTarget? {
        val target = screenState.value.leaveTarget
        dismissLeaveDialog()
        if (target != null) draftKeeper.leave()
        return target
    }

    // 책을 골랐고 모든 문장에 글이 있을 때만 저장한다. 연달아 눌러도 한 번만 저장한다.
    fun save() {
        val state = screenState.value
        val bookId = state.selectedBookId ?: return
        if (!state.isDraftDecided || state.isSaving) return
        if (!summarize(state.drafts).areAllQuotesFilled) return
        val page = pageState.text.toString().toIntOrNull()?.takeIf { it > 0 }
        val newQuotes = state.drafts.map { draft ->
            NewQuote(
                id = draft.id,
                text = draft.textState.text.toString().trim(),
                page = page,
                thought = draft.thoughtState.text.toString().trim().ifEmpty { null },
            )
        }
        screenState.update { it.copy(isSaving = true, toast = null, removedDraft = null) }
        viewModelScope.launch {
            // 저장하는 동안 화면이 사라져도 저장한 문장의 작성 중인 내용이 남지 않게 끝까지 처리한다.
            withContext(NonCancellable) { addQuotes(bookId, newQuotes) }
        }
    }

    private suspend fun addQuotes(bookId: String, newQuotes: List<NewQuote>) {
        when (quoteRepository.addQuotes(bookId, newQuotes)) {
            is AddQuotesResult.Added -> {
                draftKeeper.discard()
                settingsRepository.setLastSelectedBook(bookId)
                val result = QuoteSaveResult(bookId, newQuotes.map(NewQuote::id))
                screenState.update { it.copy(savedResult = result) }
            }

            AddQuotesResult.BookNotFound -> {
                val toast = QuoteSaveToast(++lastToastId, QuoteSaveToastType.BOOK_MISSING)
                screenState.update {
                    it.copy(isSaving = false, selectedBookId = null, toast = toast)
                }
            }
        }
    }

    fun consumeSavedResult() {
        screenState.update { state -> state.copy(savedResult = null) }
    }

    private fun deselectBook(bookId: String) {
        screenState.update { state ->
            if (state.selectedBookId == bookId) state.copy(selectedBookId = null) else state
        }
    }

    private fun summarize(drafts: List<QuoteDraft>): InputSummary = InputSummary(
        areAllQuotesFilled = drafts.all { draft -> draft.textState.text.isNotBlank() },
        // 인식한 문장은 고치지 않았어도 저장 전이면 잃을 내용이다.
        hasUnsavedInput = !isDirectInput || hasWrittenText(drafts),
        thoughtQuoteIds = drafts
            .filter { draft -> draft.thoughtState.text.isNotEmpty() }
            .map { draft -> draft.id }
            .toSet(),
    )

    private fun hasWrittenText(drafts: List<QuoteDraft>): Boolean =
        pageState.text.isNotBlank() || drafts.any { draft ->
            draft.textState.text.isNotBlank() || draft.thoughtState.text.isNotBlank()
        }

    private fun toUiState(
        state: ScreenState,
        book: Book?,
        input: InputSummary,
    ): QuoteSaveUiState {
        val shownBook = book?.takeIf { it.id == state.selectedBookId }
        return QuoteSaveUiState(
            quotes = state.drafts.map { draft ->
                QuoteDraftUiState(
                    id = draft.id,
                    textState = draft.textState,
                    thoughtState = draft.thoughtState,
                    isEditing = isDirectInput || state.editingQuoteId == draft.id,
                    showsThought = draft.id in state.openedThoughtIds ||
                        draft.id in input.thoughtQuoteIds,
                )
            },
            pageState = pageState,
            selectedBookId = state.selectedBookId,
            selectedBook = shownBook?.let {
                SelectedBookUiState(
                    id = it.id,
                    title = it.title,
                    author = it.author,
                    coverColor = it.coverColor.toInklingCoverColor(),
                    coverImage = it.coverImage,
                )
            },
            hasUnsavedInput = input.hasUnsavedInput,
            isSaving = state.isSaving,
            isSaveEnabled = shownBook != null && input.areAllQuotesFilled &&
                state.isDraftDecided && !state.isSaving,
            toast = state.toast,
            showsBookPicker = state.showsBookPicker,
            leaveTarget = state.leaveTarget,
            savedResult = state.savedResult,
            isDraftDecided = state.isDraftDecided,
            showsDraftDialog = state.askedDraft != null,
        )
    }

    private data class ScreenState(
        val drafts: List<QuoteDraft>,
        val selectedBookId: String? = null,
        val editingQuoteId: String? = null,
        val openedThoughtIds: Set<String> = emptySet(),
        val removedDraft: RemovedDraft? = null,
        val toast: QuoteSaveToast? = null,
        val showsBookPicker: Boolean = false,
        val leaveTarget: LeaveTarget? = null,
        val isSaving: Boolean = false,
        val savedResult: QuoteSaveResult? = null,
        // 이 화면에서 직접 고른 책은 이어서 쓰는 내용의 책보다 먼저다.
        val isBookPicked: Boolean = false,
        val isDraftDecided: Boolean = false,
        // 값이 있으면 이어서 쓸지 묻는 창을 띄운다.
        val askedDraft: QuoteSaveDraft? = null,
    )

    private class QuoteDraft(
        val id: String,
        val textState: TextFieldState,
        val thoughtState: TextFieldState,
    )

    private data class RemovedDraft(val draft: QuoteDraft, val index: Int)

    private data class InputSummary(
        val areAllQuotesFilled: Boolean,
        val hasUnsavedInput: Boolean,
        val thoughtQuoteIds: Set<String>,
    )

    private companion object {
        const val KEY_QUOTE_IDS = "quoteIds"
    }
}
