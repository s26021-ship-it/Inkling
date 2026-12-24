package com.project.inkling.ui.bookshelf.review

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.SaveReviewResult
import com.project.inkling.data.repository.blankToNull
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.domain.changedTo
import com.project.inkling.ui.format.bookRatingToStars
import com.project.inkling.ui.format.starsToBookRating
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ReviewBook(
    val title: String,
    val author: String,
    val publisher: String?,
    val coverColor: CoverColor?,
)

enum class ReviewError { INVALID_PERIOD, SAVE_FAILED }

/** 열려 있는 창. 날짜를 고르는 창은 연 시점의 오늘을 함께 담는다. */
sealed interface ReviewDialog {
    data object ExitConfirm : ReviewDialog

    data class DatePicker(val target: DateTarget, val today: LocalDate) : ReviewDialog
}

sealed interface ReviewUiState {
    data object Loading : ReviewUiState

    data class Content(
        val book: ReviewBook,
        val review: TextFieldState,
        val status: ReadingStatus,
        /** 0~10. 0은 별점 없음이다. */
        val stars: Int,
        val startDate: LocalDate?,
        val endDate: LocalDate?,
        val hasChanges: Boolean,
        val isSaving: Boolean,
        val dialog: ReviewDialog?,
        val error: ReviewError?,
    ) : ReviewUiState

    /** 화면을 닫는다. [isHandled]면 이미 닫았다. */
    data class Closed(val isHandled: Boolean) : ReviewUiState
}

class ReviewViewModel(
    private val bookId: String,
    private val savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository,
    private val currentTime: CurrentTime,
) : ViewModel() {
    private val review = TextFieldState(savedStateHandle[KEY_REVIEW] ?: "")
    private val mutableUiState = MutableStateFlow<ReviewUiState>(ReviewUiState.Loading)
    val uiState: StateFlow<ReviewUiState> = mutableUiState.asStateFlow()

    // 저장된 값. 바꾼 것이 있는지 비교한다.
    private var original: Book? = null

    init {
        if (savedStateHandle.get<Boolean>(KEY_EXIT_HANDLED) == true) {
            mutableUiState.value = ReviewUiState.Closed(isHandled = true)
        } else {
            viewModelScope.launch { load() }
        }
    }

    // 상태를 바꾼다. 완독이면 빈 끝난 날을 오늘로 채우고, 저장 전에 되돌리면 채운 날짜를 비운다.
    fun onStatusSelected(status: ReadingStatus) {
        val content = content ?: return
        val book = original ?: return
        if (status == content.status) return
        var endDate = content.endDate
        if (savedStateHandle.get<Boolean>(KEY_AUTO_END) == true) {
            endDate = null
            savedStateHandle[KEY_AUTO_END] = false
        }
        // 저장된 상태로 돌아온 것이면 채우지 않는다.
        if (status != book.status) {
            val changed = ReadingRecord(content.status, content.startDate, endDate)
                .changedTo(status, currentTime.today())
            if (endDate == null && changed.endDate != null) savedStateHandle[KEY_AUTO_END] = true
            endDate = changed.endDate
        }
        savedStateHandle[KEY_STATUS] = status.name
        savedStateHandle[KEY_END] = endDate?.toEpochDay()
        updateContent { it.copy(status = status, endDate = endDate, error = null) }
    }

    // 별점을 바꾼다.
    fun onStarsChange(stars: Int) {
        savedStateHandle[KEY_STARS] = stars
        updateContent { it.copy(stars = stars, error = null) }
    }

    // 시작일이나 끝난 날을 고르는 창을 연다.
    fun onDateClick(target: DateTarget) {
        showDialog(ReviewDialog.DatePicker(target, currentTime.today()))
    }

    // 날짜를 고르거나 지운다.
    fun onDateSelected(target: DateTarget, date: LocalDate?) {
        when (target) {
            DateTarget.START -> {
                savedStateHandle[KEY_START] = date?.toEpochDay()
                updateContent { it.copy(startDate = date, error = null) }
            }

            DateTarget.END -> {
                savedStateHandle[KEY_END] = date?.toEpochDay()
                savedStateHandle[KEY_AUTO_END] = false
                updateContent { it.copy(endDate = date, error = null) }
            }
        }
    }

    // 창을 닫는다.
    fun onDialogDismissed() {
        showDialog(null)
    }

    // 닫기와 뒤로. 바꾼 것이 있으면 먼저 묻는다.
    fun onCloseRequest() {
        // 불러오는 중이면 바로 닫는다. 이미 닫은 뒤의 요청은 close가 무시한다.
        val content = content
        when {
            content == null -> close()
            content.isSaving -> Unit
            hasChanges(content) -> showDialog(ReviewDialog.ExitConfirm)
            else -> close()
        }
    }

    // 쓰던 내용을 버리고 나간다.
    fun onExitConfirmed() {
        close()
    }

    // 감상 기록을 저장한다. 연달아 눌러도 한 번만 저장한다.
    fun onSaveClick() {
        val content = content ?: return
        if (content.isSaving) return
        updateContent { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val result = bookRepository.saveReview(
                bookId = bookId,
                status = content.status,
                rating = starsToBookRating(content.stars),
                startDate = content.startDate,
                endDate = content.endDate,
                review = review.text.toString().blankToNull(),
            )
            when (result) {
                SaveReviewResult.Saved, SaveReviewResult.NotFound -> close()
                SaveReviewResult.InvalidPeriod -> showError(ReviewError.INVALID_PERIOD)
                SaveReviewResult.InvalidRating -> showError(ReviewError.SAVE_FAILED)
            }
        }
    }

    // 화면이 닫혔다. 다시 닫지 않는다.
    fun onClosed() {
        savedStateHandle[KEY_EXIT_HANDLED] = true
        mutableUiState.value = ReviewUiState.Closed(isHandled = true)
    }

    private suspend fun load() {
        val book = bookRepository.getBook(bookId)
        if (book == null) {
            close()
            return
        }
        // 불러오는 동안 닫았으면 화면을 되살리지 않는다.
        if (mutableUiState.value !is ReviewUiState.Loading) return
        original = book
        // 초안은 처음 한 번만 책의 값으로 채운다.
        if (savedStateHandle.get<Boolean>(KEY_INITIALIZED) != true) {
            savedStateHandle[KEY_STATUS] = book.status.name
            savedStateHandle[KEY_STARS] = bookRatingToStars(book.rating)
            savedStateHandle[KEY_START] = book.startDate?.toEpochDay()
            savedStateHandle[KEY_END] = book.endDate?.toEpochDay()
            savedStateHandle[KEY_REVIEW] = book.review.orEmpty()
            savedStateHandle[KEY_INITIALIZED] = true
            review.edit { replace(0, length, book.review.orEmpty()) }
        }
        val content = ReviewUiState.Content(
            book = ReviewBook(
                title = book.title,
                author = book.author,
                publisher = book.publisher,
                coverColor = book.coverColor.takeIf { book.source == BookSource.MANUAL },
            ),
            review = review,
            status = ReadingStatus.valueOf(checkNotNull(savedStateHandle[KEY_STATUS])),
            stars = savedStateHandle[KEY_STARS] ?: 0,
            startDate = savedStateHandle.get<Long>(KEY_START)?.let(LocalDate::ofEpochDay),
            endDate = savedStateHandle.get<Long>(KEY_END)?.let(LocalDate::ofEpochDay),
            hasChanges = false,
            isSaving = false,
            dialog = if (savedStateHandle.get<Boolean>(KEY_EXIT_DIALOG) == true) {
                ReviewDialog.ExitConfirm
            } else {
                savedStateHandle.get<String>(KEY_DATE_DIALOG)?.let { target ->
                    ReviewDialog.DatePicker(DateTarget.valueOf(target), currentTime.today())
                }
            },
            error = null,
        )
        mutableUiState.value = content.copy(hasChanges = hasChanges(content))
        snapshotFlow { review.text.toString() }.collect { text ->
            savedStateHandle[KEY_REVIEW] = text
            updateContent { it }
        }
    }

    private val content: ReviewUiState.Content?
        get() = mutableUiState.value as? ReviewUiState.Content

    private fun updateContent(change: (ReviewUiState.Content) -> ReviewUiState.Content) {
        mutableUiState.update { state ->
            if (state is ReviewUiState.Content) {
                val changed = change(state)
                changed.copy(hasChanges = hasChanges(changed))
            } else {
                state
            }
        }
    }

    // 저장할 때와 같은 규칙으로 비교한다.
    private fun hasChanges(content: ReviewUiState.Content): Boolean {
        val book = original ?: return false
        return content.status != book.status ||
            starsToBookRating(content.stars) != book.rating ||
            content.startDate != book.startDate ||
            content.endDate != book.endDate ||
            review.text.toString().blankToNull() != book.review
    }

    private fun showDialog(dialog: ReviewDialog?) {
        savedStateHandle[KEY_EXIT_DIALOG] = dialog == ReviewDialog.ExitConfirm
        savedStateHandle[KEY_DATE_DIALOG] = (dialog as? ReviewDialog.DatePicker)?.target?.name
        updateContent { it.copy(dialog = dialog) }
    }

    private fun showError(error: ReviewError) {
        updateContent { it.copy(isSaving = false, error = error) }
    }

    private fun close() {
        if (mutableUiState.value is ReviewUiState.Closed) return
        mutableUiState.value = ReviewUiState.Closed(isHandled = false)
    }

    private companion object {
        const val KEY_INITIALIZED = "initialized"
        const val KEY_STATUS = "status"
        const val KEY_STARS = "stars"
        const val KEY_START = "startDate"
        const val KEY_END = "endDate"
        const val KEY_AUTO_END = "autoEndDate"
        const val KEY_REVIEW = "review"
        const val KEY_EXIT_DIALOG = "exitDialog"
        const val KEY_DATE_DIALOG = "dateDialog"
        const val KEY_EXIT_HANDLED = "exitHandled"
    }
}
