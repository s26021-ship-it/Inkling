package com.project.inkling.ui.bookshelf.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookQuoteSort
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.Quote
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.domain.changedTo
import com.project.inkling.domain.readingRecord
import com.project.inkling.ui.format.toLocalDate
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalCoroutinesApi::class)
class BookDetailViewModel(
    private val bookId: String,
    savedQuoteIds: SavedQuoteIds,
    private val savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository,
    private val quoteRepository: QuoteRepository,
    private val currentTime: CurrentTime,
) : ViewModel() {
    private val savedIds = savedQuoteIds.ids.toSet()
    private val quoteSortName = savedStateHandle.getStateFlow(
        KEY_QUOTE_SORT,
        (if (savedIds.isEmpty()) BookQuoteSort.PAGE else BookQuoteSort.LATEST).name,
    )
    private val isInfoExpanded = savedStateHandle.getStateFlow(KEY_INFO_EXPANDED, false)
    private val overlayName = savedStateHandle.getStateFlow(KEY_OVERLAY, BookDetailOverlay.NONE.name)
    private val toast = MutableStateFlow<BookDetailToast?>(null)
    private val exit = MutableStateFlow<BookDetailExit?>(null)

    private var isDeleting = false

    // 상태 변경과 되돌리기를 누른 순서대로 하나씩 실행한다.
    private val statusChangeOrder = Mutex()
    private var lastStatusToastId: Long? = null

    // 진행 중인 변경의 되돌리기까지 버릴 때마다 올린다.
    private var statusUndoGeneration = 0

    private val quotes = quoteSortName.flatMapLatest { sortName ->
        val sort = BookQuoteSort.valueOf(sortName)
        quoteRepository.observeBookQuotes(bookId, sort).map { list -> sort to list }
    }

    private val screenState = combine(
        isInfoExpanded,
        overlayName,
        toast,
        combine(exit, savedStateHandle.getStateFlow(KEY_EXIT_HANDLED, false), ::Pair),
    ) { isExpanded, overlay, shownToast, (exitReason, isExitHandled) ->
        ScreenState(
            isInfoExpanded = isExpanded,
            overlay = BookDetailOverlay.valueOf(overlay),
            toast = shownToast,
            exit = exitReason,
            isExitHandled = isExitHandled,
        )
    }

    // 지우면 deleteBook이 끝나기 전에 null인 책과 빈 문장 목록이 따로 온다. 어느 것이 먼저 와도
    // 이동할 때까지 지우기 전 화면이 남도록 마지막 책과 문장을 함께 둔다.
    private var lastRecords: BookRecords? = null

    val uiState: StateFlow<BookDetailUiState> = combine(
        bookRepository.observeBook(bookId),
        quotes,
        screenState,
    ) { observedBook, (observedSort, observedQuotes), screen ->
        val records = lastRecords?.takeIf { isDeleting }
            ?: BookRecords(observedBook, observedSort, observedQuotes)
        lastRecords = records
        val (book, sort, quoteList) = records
        when {
            screen.isExitHandled -> BookDetailUiState.Closed(null)
            book == null -> BookDetailUiState.Closed(screen.exit ?: BookDetailExit.GONE)

            else -> {
                val zone = currentTime.zone()
                val today = currentTime.today()
                val detailQuotes = quoteList.map { quote ->
                    quote.toDetailQuote(quote.createdAt.toLocalDate(zone), today)
                }
                BookDetailUiState.Content(
                    book = book.toDetailBook(book.reviewedAt?.toLocalDate(zone)),
                    quotes = detailQuotes,
                    quoteSort = sort,
                    savedQuoteCount = detailQuotes.count(BookDetailQuote::isJustSaved),
                    isInfoExpanded = screen.isInfoExpanded,
                    overlay = screen.overlay,
                    toast = screen.toast,
                    exit = screen.exit,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = BookDetailUiState.Loading,
    )

    init {
        showSavedToast()
    }

    // 문장 정렬을 바꾼다.
    fun onQuoteSortSelected(sort: BookQuoteSort) {
        savedStateHandle[KEY_QUOTE_SORT] = sort.name
    }

    // 책 정보를 펼치거나 접는다.
    fun onInfoExpandedChange(isExpanded: Boolean) {
        savedStateHandle[KEY_INFO_EXPANDED] = isExpanded
    }

    // 시트나 다이얼로그를 연다.
    fun onOverlayChange(overlay: BookDetailOverlay) {
        savedStateHandle[KEY_OVERLAY] = overlay.name
    }

    // 지금 화면의 책에서 [status]를 고르면 기록이 달라져 토스트가 뜨는지 알려 준다.
    fun changesRecord(status: ReadingStatus): Boolean {
        val book = (uiState.value as? BookDetailUiState.Content)?.book ?: return false
        return ReadingRecord(book.status, book.startDate, book.endDate).isChangedBy(status)
    }

    // 상태를 바꾸고 되돌릴 토스트를 띄운다. 이미 완독이면 빈 끝난 날만 채우고, 달라지는 것이 없으면
    // 아무것도 하지 않는다.
    fun onStatusSelected(status: ReadingStatus) {
        if (isDeleting) return
        val generation = statusUndoGeneration
        viewModelScope.launch {
            // 앞서 누른 변경이 끝난 뒤의 기록과 비교해야 바로 앞 기록으로 되돌릴 수 있다.
            statusChangeOrder.withLock {
                val current = bookRepository.getBook(bookId)?.readingRecord ?: return@withLock
                if (!current.isChangedBy(status)) return@withLock
                val previous = changeStatus(current, status) ?: return@withLock
                if (generation != statusUndoGeneration) return@withLock
                saveUndoRecord(previous)
                val toastId = nextToastId()
                lastStatusToastId = toastId
                showToast(
                    BookDetailToast.StatusChanged(
                        id = toastId,
                        status = status,
                        isOnlyEndDateFilled = previous.status == status,
                    ),
                )
            }
        }
    }

    private fun ReadingRecord.isChangedBy(newStatus: ReadingStatus): Boolean =
        changedTo(newStatus, currentTime.today()) != this

    // 직전에 끝난 날을 채웠고 그 전 상태를 다시 고르면 채운 날짜까지 되돌린다. 바꾸기 전 기록을 돌려준다.
    private suspend fun changeStatus(current: ReadingRecord, status: ReadingStatus): ReadingRecord? {
        val autoFill = readAutoFill()
        if (autoFill != null && status == autoFill.before.status && current == autoFill.after) {
            bookRepository.restoreReadingRecord(bookId, autoFill.before)
            return current
        }
        val previous = bookRepository.changeReadingStatus(bookId, status) ?: return null
        val filledDate = bookRepository.getBook(bookId)?.endDate
        // 이미 완독인 책의 날짜만 채운 것은 돌아갈 이전 상태가 없어 기억하지 않는다. 기억하면 완독을 또
        // 골랐을 때 날짜를 지우게 된다.
        val isFilledByStatusChange = previous.status != status && previous.endDate == null
        saveAutoFill(previous, filledDate.takeIf { isFilledByStatusChange })
        return previous
    }

    // 감상 기록이나 책 정보 화면으로 가면 그 화면의 저장을 덮지 않도록 상태 되돌리기를 버린다.
    fun discardStatusUndo() {
        statusUndoGeneration += 1
        clearUndoRecord()
        toast.update { shown -> shown.takeUnless { it is BookDetailToast.StatusChanged } }
    }

    // 토스트를 되돌리기 없이 치운다. 상태 되돌리기도 함께 버린다.
    fun discardToast() {
        clearUndoRecord()
        toast.value = null
    }

    // 토스트의 되돌리기를 누른다.
    fun onToastAction(toastId: Long) {
        val shown = toast.value ?: return
        if (shown.id != toastId) return
        toast.value = null
        when (shown) {
            is BookDetailToast.StatusChanged -> {
                val previous = readUndoRecord() ?: return
                clearUndoRecord()
                viewModelScope.launch {
                    statusChangeOrder.withLock {
                        // 그사이 다른 상태로 바꿨으면 그 변경을 덮지 않는다.
                        if (lastStatusToastId == toastId) {
                            bookRepository.restoreReadingRecord(bookId, previous)
                        }
                    }
                }
            }

            is BookDetailToast.QuotesSaved -> Unit
        }
    }

    // 토스트가 되돌리기 없이 닫힌다.
    fun onToastDismissed(toastId: Long) {
        if (toast.value?.id == toastId) discardToast()
    }

    // 책과 문장을 지운다.
    fun onDeleteConfirmed() {
        if (isDeleting) return
        isDeleting = true
        onOverlayChange(BookDetailOverlay.NONE)
        viewModelScope.launch {
            // 결과가 NotFound여도 책은 없으므로 목록으로 간다.
            try {
                bookRepository.deleteBook(bookId)
            } catch (exception: Exception) {
                // 지우지 못했으면 지우기 전 내용에 멈춰 있지 않게 한다.
                isDeleting = false
                throw exception
            }
            toast.value = null
            exit.value = BookDetailExit.DELETED
        }
    }

    // 화면이 이동을 마쳤다. 다시 보내지 않는다.
    fun onExitHandled() {
        savedStateHandle[KEY_EXIT_HANDLED] = true
        exit.value = null
    }

    private fun showSavedToast() {
        if (savedIds.isEmpty() || savedStateHandle.get<Boolean>(KEY_SAVED_TOAST_SHOWN) == true) return
        viewModelScope.launch {
            savedStateHandle[KEY_SAVED_TOAST_SHOWN] = true
            val count = quoteRepository.observeBookQuotes(bookId).first().count { it.id in savedIds }
            if (count > 0) showToast(BookDetailToast.QuotesSaved(nextToastId(), count))
        }
    }

    private fun showToast(newToast: BookDetailToast) {
        // 덮이는 토스트의 되돌리기는 더 누를 수 없다.
        if (newToast !is BookDetailToast.StatusChanged) clearUndoRecord()
        toast.value = newToast
    }

    private fun nextToastId(): Long {
        val nextId = (savedStateHandle.get<Long>(KEY_TOAST_ID) ?: 0L) + 1
        savedStateHandle[KEY_TOAST_ID] = nextId
        return nextId
    }

    private fun saveUndoRecord(record: ReadingRecord) {
        savedStateHandle[KEY_UNDO_STATUS] = record.status.name
        savedStateHandle[KEY_UNDO_START] = record.startDate?.toEpochDay()
        savedStateHandle[KEY_UNDO_END] = record.endDate?.toEpochDay()
    }

    private fun readUndoRecord(): ReadingRecord? {
        val status = savedStateHandle.get<String>(KEY_UNDO_STATUS) ?: return null
        return ReadingRecord(
            status = ReadingStatus.valueOf(status),
            startDate = savedStateHandle.get<Long>(KEY_UNDO_START)?.let(LocalDate::ofEpochDay),
            endDate = savedStateHandle.get<Long>(KEY_UNDO_END)?.let(LocalDate::ofEpochDay),
        )
    }

    private fun clearUndoRecord() {
        savedStateHandle.remove<String>(KEY_UNDO_STATUS)
        savedStateHandle.remove<Long>(KEY_UNDO_START)
        savedStateHandle.remove<Long>(KEY_UNDO_END)
    }

    private fun saveAutoFill(before: ReadingRecord, filledDate: LocalDate?) {
        savedStateHandle[KEY_AUTO_STATUS] = before.status.name.takeIf { filledDate != null }
        savedStateHandle[KEY_AUTO_START] = before.startDate?.toEpochDay()
        savedStateHandle[KEY_AUTO_END] = filledDate?.toEpochDay()
    }

    private fun readAutoFill(): AutoFill? {
        val status = savedStateHandle.get<String>(KEY_AUTO_STATUS) ?: return null
        val filledDate = savedStateHandle.get<Long>(KEY_AUTO_END) ?: return null
        val before = ReadingRecord(
            status = ReadingStatus.valueOf(status),
            startDate = savedStateHandle.get<Long>(KEY_AUTO_START)?.let(LocalDate::ofEpochDay),
            endDate = null,
        )
        return AutoFill(
            before = before,
            after = before.copy(
                status = ReadingStatus.FINISHED,
                endDate = LocalDate.ofEpochDay(filledDate),
            ),
        )
    }

    private fun Book.toDetailBook(reviewedOn: LocalDate?) = BookDetailBook(
        id = id,
        title = title,
        author = author,
        publisher = publisher,
        publishYear = publishYear,
        pageCount = pageCount,
        isbn = isbn13,
        description = description,
        source = source,
        coverColor = coverColor,
        coverImage = coverImage,
        status = status,
        rating = rating,
        startDate = startDate,
        endDate = endDate,
        review = review,
        reviewedOn = reviewedOn,
    )

    private fun Quote.toDetailQuote(savedOn: LocalDate, today: LocalDate) = BookDetailQuote(
        id = id,
        text = text,
        page = page,
        thought = thought,
        savedOn = savedOn,
        isJustSaved = id in savedIds,
        isSavedToday = savedOn == today,
    )

    /** 상태를 바꾸며 끝난 날을 채우기 전과 뒤. */
    private data class AutoFill(val before: ReadingRecord, val after: ReadingRecord)

    private data class BookRecords(
        val book: Book?,
        val quoteSort: BookQuoteSort,
        val quotes: List<Quote>,
    )

    private data class ScreenState(
        val isInfoExpanded: Boolean,
        val overlay: BookDetailOverlay,
        val toast: BookDetailToast?,
        val exit: BookDetailExit?,
        val isExitHandled: Boolean,
    )

    private companion object {
        const val KEY_QUOTE_SORT = "quoteSort"
        const val KEY_INFO_EXPANDED = "infoExpanded"
        const val KEY_OVERLAY = "overlay"
        const val KEY_TOAST_ID = "toastId"
        const val KEY_UNDO_STATUS = "undoStatus"
        const val KEY_UNDO_START = "undoStart"
        const val KEY_UNDO_END = "undoEnd"
        const val KEY_AUTO_STATUS = "autoFillStatus"
        const val KEY_AUTO_START = "autoFillStart"
        const val KEY_AUTO_END = "autoFillEnd"
        const val KEY_SAVED_TOAST_SHOWN = "savedToastShown"
        const val KEY_EXIT_HANDLED = "exitHandled"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
