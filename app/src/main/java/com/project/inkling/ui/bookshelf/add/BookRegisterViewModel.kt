package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.cover.mayNeedSupplement
import com.project.inkling.data.draft.BookRegisterDraft
import com.project.inkling.data.draft.DraftKeeper
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.isSaved
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.NewBook
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BookRegisterViewModel(
    private val initialTitle: String,
    private val savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository,
    private val bookSearchRepository: BookSearchRepository,
    draftStore: DraftStore,
) : ViewModel() {
    // 저장을 연달아 눌러도 한 권만 담기도록 화면에 들어올 때 정한다.
    private var bookId: String = savedStateHandle.get<String>(KEY_BOOK_ID)
        ?: UUID.randomUUID().toString().also { savedStateHandle[KEY_BOOK_ID] = it }

    private val fields = BookRegisterFields(
        title = savedTextFieldState(savedStateHandle, KEY_TITLE, viewModelScope, initialTitle),
        author = savedTextFieldState(savedStateHandle, KEY_AUTHOR, viewModelScope),
        publisher = savedTextFieldState(savedStateHandle, KEY_PUBLISHER, viewModelScope),
        pageCount = savedTextFieldState(savedStateHandle, KEY_PAGE_COUNT, viewModelScope),
    )
    private val searchQuery =
        savedTextFieldState(savedStateHandle, KEY_SEARCH_QUERY, viewModelScope)
    private val searcher = BookSearcher(
        queryState = searchQuery,
        coroutineScope = viewModelScope,
        searchRepository = bookSearchRepository,
        bookRepository = bookRepository,
        savedStateHandle = savedStateHandle,
    )

    // 작성 중인 내용을 저장하는 쪽이 바뀐 것을 알 수 있게 상태로 둔다.
    private var filledBook: FilledBook? by mutableStateOf(FilledBook.restoreFrom(savedStateHandle))
    private var pickedColor: CoverColor? by mutableStateOf(
        savedStateHandle.get<Int>(KEY_PICKED_COLOR)?.let(::CoverColor),
    )
    private val draftKeeper = DraftKeeper(
        draftStore = draftStore,
        key = DraftKey.BookRegister,
        savedStateHandle = savedStateHandle,
        currentDraft = ::currentDraft,
    )
    private var askedDraft: BookRegisterDraft? = null
    private var supplementJob: Job? = null

    private val mutableUiState = MutableStateFlow(
        BookRegisterUiState(
            fields = fields,
            searchQuery = searchQuery,
            sheet = savedStateHandle.get<String>(KEY_SHEET)?.let(BookRegisterSheet::valueOf),
            isLeaveDialogShown = savedStateHandle.get<Boolean>(KEY_LEAVE_DIALOG) == true,
        ),
    )
    val uiState: StateFlow<BookRegisterUiState> = mutableUiState.asStateFlow()

    init {
        refreshForm()
        // 복원한 화면에 표지가 없으면 다시 찾는다.
        supplementFilledBook()
        searcher.start()
        viewModelScope.launch {
            searcher.state.collect { search -> mutableUiState.update { it.copy(search = search) } }
        }
        viewModelScope.launch {
            snapshotFlow { formTexts() }.collect { refreshForm() }
        }
        observeSameBook()
        viewModelScope.launch { loadDraft() }
    }

    fun openSearchSheet() = showSheet(BookRegisterSheet.Search)

    fun openColorSheet() = showSheet(BookRegisterSheet.Color)

    fun dismissSheet() = showSheet(null)

    fun submitSearch() = searcher.submit()

    fun retrySearch() = searcher.retry()

    fun loadMoreResults() = searcher.loadNextPage()

    fun onResultShown(foundBookId: String) = searcher.supplement(foundBookId)

    // 검색 결과를 입력 칸에 채운다. 표지는 가져온 것을 쓰므로 고른 색을 지운다.
    // 결과 목록은 검색어가 있는 동안 보이므로, 고르면 검색어를 지워 입력 폼으로 돌아간다.
    fun onSearchResultSelected(foundBookId: String) {
        val results = uiState.value.search as? BookSearchState.Results ?: return
        val result = results.books.firstOrNull { it.id == foundBookId }?.result ?: return

        filledBook = FilledBook.from(result).also { it.saveTo(savedStateHandle) }
        changePickedColor(null)
        fields.title.setTextAndPlaceCursorAtEnd(result.title)
        fields.author.setTextAndPlaceCursorAtEnd(result.author)
        fields.publisher.setTextAndPlaceCursorAtEnd(result.publisher.orEmpty())
        fields.pageCount.setTextAndPlaceCursorAtEnd(result.pageCount?.toString().orEmpty())
        searchQuery.clearText()
        refreshForm()
        supplementFilledBook()
    }

    // 고른 책에 표지가 없거나 도서관 기본 이미지일 수 있으면 따로 찾는다. 답이 왔을 때 고른 책이 같을 때만 채운다.
    private fun supplementFilledBook() {
        supplementJob?.cancel()
        val selection = filledBook?.takeIf { mayNeedSupplement(it.coverUrl) }
        mutableUiState.update { it.copy(isCoverSearching = selection != null) }
        if (selection == null) return
        supplementJob = viewModelScope.launch {
            val answer = bookSearchRepository.supplement(selection.toSearchResult())
            mutableUiState.update { it.copy(isCoverSearching = false) }
            if (filledBook != selection) return@launch
            filledBook = selection.supplementedWith(answer).also { it.saveTo(savedStateHandle) }
            refreshForm()
        }
    }

    fun pickCoverColor(color: CoverColor) {
        changePickedColor(color)
        refreshForm()
    }

    // 가져온 표지 대신 색 표지를 쓴다.
    fun useColorCover() = pickCoverColor(CoverColor.DEFAULT_MANUAL)

    // 바로 닫아도 되면 true다. 쓰던 내용이 있으면 확인 창을 띄우고, 담는 중이거나 담은 뒤에는 막는다.
    fun onBackClick(): Boolean {
        if (askedDraft != null || uiState.value.isSaving) return false
        if (!isDirty()) {
            draftKeeper.leave()
            return true
        }
        setLeaveDialog(true)
        return false
    }

    fun dismissLeaveDialog() = setLeaveDialog(false)

    // 쓰던 내용을 버린다. 나가도 되면 true이고, 담는 중이거나 담은 뒤에는 막는다.
    fun confirmLeave(): Boolean {
        dismissLeaveDialog()
        if (uiState.value.isSaving) return false
        draftKeeper.leave()
        return true
    }

    // 쓰던 내용을 화면에 채우고 이어서 쓴다.
    fun continueDraft() = answerDraft { draft -> restore(draft) }

    // 쓰던 내용을 지우고 새로 쓴다.
    fun startNewDraft() = answerDraft {}

    // 앱이 가려지면 곧 종료될 수 있어 마지막 내용을 바로 저장한다.
    fun saveDraftNow() = draftKeeper.saveNow()

    override fun onCleared() = draftKeeper.release()

    // 책장에 담는다. 저장하는 동안 다시 눌러도 한 번만 담는다.
    fun onAddClick() {
        // 검색 결과가 폼을 가린 동안에는 보이지 않는 이전 선택을 담지 않는다.
        val isFormHidden = uiState.value.search != BookSearchState.Idle
        if (!draftKeeper.isStarted || isFormHidden || uiState.value.isSaving) return
        if (!hasRequiredText()) return
        val formBook = toNewBook()
        // 표지가 아직 없으면 오는 중인 답을 기다리거나, 못 받은 것은 한 번 더 찾는다.
        val unfilled = filledBook
            ?.takeIf { isFillIntact() && mayNeedSupplement(it.coverUrl) }
        dismissLeaveDialog()
        mutableUiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            // 저장하는 동안 화면이 사라져도 담은 책의 작성 중인 내용이 남지 않게 끝까지 처리한다.
            withContext(NonCancellable) {
                val newBook = unfilled?.let { formBook.supplementedBy(it) } ?: formBook
                // 이미 담긴 id(AlreadyAdded)도 책장에 있으니 성공이다.
                bookRepository.addBook(newBook)
                draftKeeper.discard()
            }
            mutableUiState.update { it.copy(addedBookId = formBook.id) }
        }
    }

    private suspend fun NewBook.supplementedBy(selection: FilledBook): NewBook {
        val answer = bookSearchRepository.supplementWithin(selection.toSearchResult())
        return copy(
            description = answer.description,
            coverUrl = answer.coverUrl.takeIf { coverColor == null },
        )
    }

    fun onAddedBookConsumed() {
        // 이동이 끝나기 전에 다시 눌리지 않도록 isSaving은 그대로 둔다.
        mutableUiState.update { it.copy(addedBookId = null) }
    }

    private suspend fun loadDraft() {
        if (draftKeeper.wasDecided) {
            if (bookRepository.isSaved(bookId)) {
                // 담은 직후 시스템이 화면을 정리했다. 다시 담지 않고 마친 것으로 처리한다.
                draftKeeper.discard()
                dismissLeaveDialog()
                mutableUiState.update { it.copy(isSaving = true, addedBookId = bookId) }
            } else {
                // 입력한 내용은 savedStateHandle에서 이미 채웠다. 남은 내용을 읽어야 지울 수도 있다.
                val ownId = bookId
                draftKeeper.readOwn { draft -> draft.newBookId == ownId }
                startWriting()
            }
            return
        }
        val draft = draftKeeper.read()?.takeUnless { bookRepository.isSaved(it.newBookId) }
        if (draft == null) {
            startWriting()
        } else {
            askedDraft = draft
            setLeaveDialog(false)
            mutableUiState.update { it.copy(isDraftDialogShown = true) }
        }
    }

    private fun answerDraft(apply: (BookRegisterDraft) -> Unit) {
        val draft = askedDraft ?: return
        askedDraft = null
        mutableUiState.update { it.copy(isDraftDialogShown = false) }
        apply(draft)
        viewModelScope.launch { startWriting() }
    }

    // 이때부터 쓰는 내용을 저장한다.
    private suspend fun startWriting() {
        draftKeeper.start()
        refreshForm()
        draftKeeper.keepSaving(snapshotFlow { currentDraft() })
    }

    private fun restore(draft: BookRegisterDraft) {
        bookId = draft.newBookId
        savedStateHandle[KEY_BOOK_ID] = bookId
        filledBook = draft.filledBook?.toFilledBook()?.also { it.saveTo(savedStateHandle) }
        changePickedColor(draft.pickedColorRgb?.let(::CoverColor))
        fields.title.setTextAndPlaceCursorAtEnd(draft.title)
        fields.author.setTextAndPlaceCursorAtEnd(draft.author)
        fields.publisher.setTextAndPlaceCursorAtEnd(draft.publisher)
        fields.pageCount.setTextAndPlaceCursorAtEnd(draft.pageCount)
        supplementFilledBook()
    }

    private fun currentDraft(): BookRegisterDraft? {
        if (!isDirty()) return null
        return BookRegisterDraft(
            newBookId = bookId,
            title = fields.title.text.toString(),
            author = fields.author.text.toString(),
            publisher = fields.publisher.text.toString(),
            pageCount = fields.pageCount.text.toString(),
            pickedColorRgb = pickedColor?.rgb,
            filledBook = filledBook?.toDraft(),
        )
    }

    private fun observeSameBook() {
        val titleAndAuthor = snapshotFlow {
            fields.title.text.toString().trim() to fields.author.text.toString().trim()
        }.distinctUntilChanged()
        viewModelScope.launch {
            // 책장의 책 수가 바뀌면 다시 찾는다.
            combine(titleAndAuthor, bookRepository.observeBookCount()) { texts, _ -> texts }
                .collectLatest { (title, author) ->
                    // 제목이나 저자를 고치면 이전 안내를 바로 치운다.
                    val shown = uiState.value.sameBook
                    if (shown != null && (shown.title != title || shown.author != author)) {
                        mutableUiState.update { it.copy(sameBook = null) }
                    }
                    val sameBook = findSameBook(title, author)
                    mutableUiState.update { it.copy(sameBook = sameBook) }
                }
        }
    }

    private suspend fun findSameBook(title: String, author: String): SameBook? {
        if (title.isEmpty() || author.isEmpty()) return null
        val found = bookRepository.findSameBooks(title, author)
            .firstOrNull { it.book.id != bookId }
            ?: return null
        return SameBook(
            bookId = found.book.id,
            title = title,
            author = author,
            publisher = found.book.publisher,
            coverColor = found.book.coverColor,
            coverImage = found.book.coverImage,
            quoteCount = found.quoteCount,
        )
    }

    private fun formTexts(): List<String> = listOf(
        fields.title.text.toString(),
        fields.author.text.toString(),
        fields.publisher.text.toString(),
        fields.pageCount.text.toString(),
    )

    private fun refreshForm() {
        val isCoverFetched = pickedColor == null && isFillIntact()
        mutableUiState.update {
            it.copy(
                coverColor = coverColor(),
                isCoverFetched = isCoverFetched,
                coverImage = filledBook?.coverUrl
                    ?.takeIf { isCoverFetched }
                    ?.let(BookCoverImage::Library),
                canSave = draftKeeper.isStarted && hasRequiredText(),
                isDirty = isDirty(),
            )
        }
    }

    private fun isFillIntact(): Boolean =
        filledBook?.isIntact(fields.title.text, fields.author.text) == true

    private fun coverColor(): CoverColor? =
        pickedColor ?: CoverColor.DEFAULT_MANUAL.takeUnless { isFillIntact() }

    private fun hasRequiredText(): Boolean =
        fields.title.text.isNotBlank() && fields.author.text.isNotBlank()

    private fun isDirty(): Boolean {
        val isDefaultColor = pickedColor == null || pickedColor == CoverColor.DEFAULT_MANUAL
        return formTexts() != listOf(initialTitle, "", "", "") ||
            filledBook != null ||
            !isDefaultColor
    }

    private fun toNewBook(): NewBook {
        val intactBook = filledBook?.takeIf { isFillIntact() }
        return NewBook(
            id = bookId,
            title = fields.title.text.toString().trim(),
            author = fields.author.text.toString().trim(),
            publisher = fields.publisher.text.toString().trim().ifEmpty { null },
            publishYear = intactBook?.publishYear,
            pageCount = fields.pageCount.text.toString().toIntOrNull()?.takeIf { it > 0 },
            isbn13 = intactBook?.isbn13,
            description = intactBook?.description,
            source = if (intactBook == null) BookSource.MANUAL else BookSource.LIBRARY,
            coverUrl = intactBook?.coverUrl?.takeIf { pickedColor == null },
            coverColor = coverColor(),
        )
    }

    private fun changePickedColor(color: CoverColor?) {
        pickedColor = color
        savedStateHandle[KEY_PICKED_COLOR] = color?.rgb
    }

    private fun showSheet(sheet: BookRegisterSheet?) {
        savedStateHandle[KEY_SHEET] = sheet?.name
        mutableUiState.update { it.copy(sheet = sheet) }
    }

    private fun setLeaveDialog(isShown: Boolean) {
        savedStateHandle[KEY_LEAVE_DIALOG] = isShown
        mutableUiState.update { it.copy(isLeaveDialogShown = isShown) }
    }

    private companion object {
        const val KEY_BOOK_ID = "bookId"
        const val KEY_TITLE = "title"
        const val KEY_AUTHOR = "author"
        const val KEY_PUBLISHER = "publisher"
        const val KEY_PAGE_COUNT = "pageCount"
        const val KEY_SEARCH_QUERY = "searchQuery"
        const val KEY_PICKED_COLOR = "pickedColor"
        const val KEY_SHEET = "sheet"
        const val KEY_LEAVE_DIALOG = "leaveDialog"
    }
}
