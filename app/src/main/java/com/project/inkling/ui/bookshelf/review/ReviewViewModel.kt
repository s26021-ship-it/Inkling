package com.project.inkling.ui.bookshelf.review

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.draft.DraftKeeper
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.ReviewDraft
import com.project.inkling.data.draft.ReviewValues
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.SaveReviewResult
import com.project.inkling.data.repository.blankToNull
import com.project.inkling.domain.Book
import com.project.inkling.domain.CoverColor
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.domain.changedTo
import com.project.inkling.ui.format.bookRatingToStars
import com.project.inkling.ui.format.starsToBookRating
import java.time.LocalDate
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class ReviewBook(
    val title: String,
    val author: String,
    val publisher: String?,
    val coverColor: CoverColor?,
    val coverImage: BookCoverImage? = null,
)

enum class ReviewError { INVALID_PERIOD, SAVE_FAILED }

/** 열려 있는 창. 날짜를 고르는 창은 연 시점의 오늘을 함께 담는다. */
sealed interface ReviewDialog {
    data object ExitConfirm : ReviewDialog

    /** 남아 있는 내용을 이어서 쓸지 묻는다. */
    data object DraftRestore : ReviewDialog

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
    draftStore: DraftStore,
) : ViewModel() {
    private val review = TextFieldState(savedStateHandle[KEY_REVIEW] ?: "")
    private val mutableUiState = MutableStateFlow<ReviewUiState>(ReviewUiState.Loading)
    val uiState: StateFlow<ReviewUiState> = mutableUiState.asStateFlow()

    // 저장된 값. 바꾼 것이 있는지 비교한다.
    private var original: Book? = null
    private val draftKeeper = DraftKeeper(
        draftStore = draftStore,
        key = DraftKey.review(bookId),
        savedStateHandle = savedStateHandle,
        currentDraft = ::currentDraft,
    )
    private var askedDraft: ReviewDraft? = null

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
            content == null -> {
                draftKeeper.leave()
                close()
            }

            content.isSaving || askedDraft != null -> Unit
            hasChanges(content) -> showDialog(ReviewDialog.ExitConfirm)
            else -> {
                draftKeeper.leave()
                close()
            }
        }
    }

    // 쓰던 내용을 버리고 나간다.
    fun onExitConfirmed() {
        draftKeeper.leave()
        close()
    }

    // 쓰던 내용을 화면에 채우고 이어서 쓴다.
    fun continueDraft() {
        val draft = takeAskedDraft() ?: return
        fillWith(draft.written)
        savedStateHandle[KEY_AUTO_END] = draft.isEndDateAutoFilled
        updateContent { content ->
            content.copy(
                status = draft.written.status,
                stars = bookRatingToStars(draft.written.rating),
                startDate = draft.written.startDay?.let(LocalDate::ofEpochDay),
                endDate = draft.written.endDay?.let(LocalDate::ofEpochDay),
            )
        }
        viewModelScope.launch { startWriting() }
    }

    // 쓰던 내용을 지우고 새로 쓴다.
    fun startNewDraft() {
        takeAskedDraft() ?: return
        viewModelScope.launch { startWriting() }
    }

    // 앱이 가려지면 곧 종료될 수 있어 마지막 내용을 바로 저장한다.
    fun saveDraftNow() = draftKeeper.saveNow()

    override fun onCleared() = draftKeeper.release()

    // 감상 기록을 저장한다. 연달아 눌러도 한 번만 저장한다.
    fun onSaveClick() {
        val content = content ?: return
        if (!draftKeeper.isStarted || content.isSaving) return
        updateContent { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            // 저장하는 동안 화면이 사라져도 저장한 감상의 작성 중인 내용이 남지 않게 끝까지 처리한다.
            val result = withContext(NonCancellable) { saveReview(content) }
            when (result) {
                SaveReviewResult.Saved, SaveReviewResult.NotFound -> close()
                SaveReviewResult.InvalidPeriod -> showError(ReviewError.INVALID_PERIOD)
                SaveReviewResult.InvalidRating -> showError(ReviewError.SAVE_FAILED)
            }
        }
    }

    private suspend fun saveReview(content: ReviewUiState.Content): SaveReviewResult {
        val result = bookRepository.saveReview(
            bookId = bookId,
            status = content.status,
            rating = starsToBookRating(content.stars),
            startDate = content.startDate,
            endDate = content.endDate,
            review = review.text.toString().blankToNull(),
        )
        if (result == SaveReviewResult.Saved || result == SaveReviewResult.NotFound) {
            draftKeeper.discard()
        }
        return result
    }

    // 화면이 닫혔다. 다시 닫지 않는다.
    fun onClosed() {
        savedStateHandle[KEY_EXIT_HANDLED] = true
        mutableUiState.value = ReviewUiState.Closed(isHandled = true)
    }

    private suspend fun load() {
        val book = bookRepository.getBook(bookId)
        if (book == null) {
            draftKeeper.discard()
            close()
            return
        }
        val savedValues = book.toReviewValues()
        // 이미 정한 화면은 savedStateHandle로 채운다. 남은 내용은 같은 책의 아래 감상 화면이
        // 쓴 것일 수 있는데 구별할 id가 없어, 읽지 않고 지우지도 않는다.
        val draft = if (draftKeeper.wasDecided) {
            null
        } else {
            // 저장된 값과 같으면 이어서 쓸 것이 없다.
            draftKeeper.read()
                ?.let { it.copy(written = it.writtenOver(savedValues)) }
                ?.takeIf { it.written != savedValues }
        }
        // 불러오는 동안 닫았으면 화면을 되살리지 않는다.
        if (mutableUiState.value !is ReviewUiState.Loading) return
        original = book
        // 이어서 쓸지 정하기 전까지만 책의 값으로 채운다.
        if (!draftKeeper.wasDecided) fillWith(savedValues)
        val content = ReviewUiState.Content(
            book = ReviewBook(
                title = book.title,
                author = book.author,
                publisher = book.publisher,
                coverColor = book.coverColor,
                coverImage = book.coverImage,
            ),
            review = review,
            status = ReadingStatus.valueOf(checkNotNull(savedStateHandle[KEY_STATUS])),
            stars = savedStateHandle[KEY_STARS] ?: 0,
            startDate = savedStateHandle.get<Long>(KEY_START)?.let(LocalDate::ofEpochDay),
            endDate = savedStateHandle.get<Long>(KEY_END)?.let(LocalDate::ofEpochDay),
            hasChanges = false,
            isSaving = false,
            dialog = if (draft != null) ReviewDialog.DraftRestore else restoredDialog(),
            error = null,
        )
        mutableUiState.value = content.copy(hasChanges = hasChanges(content))
        if (draft == null) startWriting() else askedDraft = draft
    }

    private fun restoredDialog(): ReviewDialog? {
        if (savedStateHandle.get<Boolean>(KEY_EXIT_DIALOG) == true) return ReviewDialog.ExitConfirm
        return savedStateHandle.get<String>(KEY_DATE_DIALOG)?.let { target ->
            ReviewDialog.DatePicker(DateTarget.valueOf(target), currentTime.today())
        }
    }

    private fun takeAskedDraft(): ReviewDraft? {
        val draft = askedDraft ?: return null
        askedDraft = null
        showDialog(null)
        return draft
    }

    // 이때부터 쓰는 내용을 저장한다.
    private suspend fun startWriting() {
        draftKeeper.start()
        viewModelScope.launch {
            val reviewText = snapshotFlow { review.text.toString() }
            draftKeeper.keepSaving(
                combine(mutableUiState, reviewText) { _, _ -> currentDraft() },
            )
        }
        snapshotFlow { review.text.toString() }.collect { text ->
            savedStateHandle[KEY_REVIEW] = text
            updateContent { it }
        }
    }

    private fun fillWith(values: ReviewValues) {
        savedStateHandle[KEY_STATUS] = values.status.name
        savedStateHandle[KEY_STARS] = bookRatingToStars(values.rating)
        savedStateHandle[KEY_START] = values.startDay
        savedStateHandle[KEY_END] = values.endDay
        savedStateHandle[KEY_REVIEW] = values.review.orEmpty()
        review.edit { replace(0, length, values.review.orEmpty()) }
    }

    private fun currentDraft(): ReviewDraft? {
        val content = content ?: return null
        val book = original ?: return null
        if (!hasChanges(content)) return null
        return ReviewDraft(
            bookId = bookId,
            original = book.toReviewValues(),
            written = content.toReviewValues(),
            isEndDateAutoFilled = savedStateHandle.get<Boolean>(KEY_AUTO_END) == true,
        )
    }

    // 저장할 때와 같은 규칙으로 바꾼다.
    private fun ReviewUiState.Content.toReviewValues() = ReviewValues(
        status = status,
        rating = starsToBookRating(stars),
        startDay = startDate?.toEpochDay(),
        endDay = endDate?.toEpochDay(),
        review = review.text.toString().blankToNull(),
    )

    private fun Book.toReviewValues() = ReviewValues(
        status = status,
        rating = rating,
        startDay = startDate?.toEpochDay(),
        endDay = endDate?.toEpochDay(),
        review = review,
    )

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

    private fun hasChanges(content: ReviewUiState.Content): Boolean {
        val book = original ?: return false
        return content.toReviewValues() != book.toReviewValues()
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
