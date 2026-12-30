package com.project.inkling.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.R
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.QuoteFont
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val bookRepository: BookRepository,
    private val quoteRepository: QuoteRepository,
    private val settingsRepository: SettingsRepository,
    private val recordsRepository: RecordsRepository,
    private val currentTime: CurrentTime,
) : ViewModel() {
    private val deleteDialog = MutableStateFlow<DeleteRecordsDialog?>(null)
    private val timePickerTime = MutableStateFlow<LocalTime?>(null)
    private val isQuoteFontSheetOpen = MutableStateFlow(false)
    private val toast = MutableStateFlow<SettingsToast?>(null)
    private var confirmedPickerTime: LocalTime? = null
    private var lastToastId = 0L

    private val _isRecordsCleared = MutableStateFlow(false)

    // 화면이 없는 동안 끝나도 남아 있다가 한 번만 처리되도록 이벤트 흐름 대신 상태로 둔다.
    val isRecordsCleared: StateFlow<Boolean> = _isRecordsCleared.asStateFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        recordCounts(),
        settingsRepository.observeSettings(),
        combine(deleteDialog, timePickerTime, isQuoteFontSheetOpen, ::OpenWindows),
        toast,
    ) { counts, settings, windows, currentToast ->
        SettingsUiState.Content(
            finishedBookCount = counts.finishedBooks,
            quoteCount = counts.quotes,
            monthlyQuoteCount = counts.monthlyQuotes,
            isNotificationEnabled = settings.isNotificationEnabled,
            notificationTime = settings.notificationTime,
            deleteDialog = windows.deleteDialog,
            timePickerTime = windows.timePickerTime,
            quoteFont = settings.quoteFont,
            isQuoteFontSheetOpen = windows.isQuoteFontSheetOpen,
            toast = currentToast,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SettingsUiState.Loading,
    )

    // 켬 여부만 저장한다. 권한은 화면이 요청하고, 예약은 저장된 값을 보는 DailyNotificationObserver가 한다.
    fun setNotificationEnabled(isEnabled: Boolean) {
        viewModelScope.launch { settingsRepository.setNotificationEnabled(isEnabled) }
    }

    // 저장된 시간에서 고르기를 시작한다.
    fun openTimePicker() {
        if (hasOpenWindow()) return
        viewModelScope.launch {
            val savedTime = settingsRepository.observeSettings().first().notificationTime
            // 읽는 동안 다른 창이 열렸을 수 있다.
            if (hasOpenWindow()) return@launch
            confirmedPickerTime = null
            timePickerTime.value = savedTime
        }
    }

    fun selectPickerTime(time: LocalTime) {
        timePickerTime.update { current -> current?.let { time } }
    }

    // 시트가 내려가는 동안 다시 눌러도 같은 시간은 한 번만 저장한다.
    fun confirmPickerTime() {
        val time = timePickerTime.value ?: return
        if (time == confirmedPickerTime) return
        confirmedPickerTime = time
        viewModelScope.launch { settingsRepository.setNotificationTime(time) }
    }

    fun dismissTimePicker() {
        timePickerTime.value = null
    }

    fun openQuoteFontSheet() {
        if (hasOpenWindow()) return
        isQuoteFontSheetOpen.value = true
    }

    fun selectQuoteFont(quoteFont: QuoteFont) {
        viewModelScope.launch { settingsRepository.setQuoteFont(quoteFont) }
    }

    fun dismissQuoteFontSheet() {
        isQuoteFontSheetOpen.value = false
    }

    // 설명의 문장 수는 열 때의 값으로 고정해, 지우는 동안 0으로 바뀌어 보이지 않게 한다.
    fun openDeleteDialog(quoteCount: Int) {
        if (hasOpenWindow()) return
        deleteDialog.value = DeleteRecordsDialog(quoteCount)
    }

    fun dismissDeleteDialog() {
        deleteDialog.update { current -> current?.takeIf { it.isClearing } }
    }

    // 연속으로 눌러도 한 번만 지우고, 다 지운 뒤에 완료를 알린다.
    fun confirmDelete() {
        val dialog = deleteDialog.value
        if (dialog == null || dialog.isClearing) return
        deleteDialog.value = dialog.copy(isClearing = true)
        viewModelScope.launch {
            try {
                recordsRepository.clearAllRecords()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                deleteDialog.value = null
                showToast(SettingsMessage(R.string.settings_delete_failed))
                return@launch
            }
            deleteDialog.value = null
            _isRecordsCleared.value = true
        }
    }

    // 완료를 처음 가져간 쪽만 true를 받는다.
    fun consumeRecordsCleared(): Boolean =
        _isRecordsCleared.compareAndSet(expect = true, update = false)

    fun showPreparingToast() = showToast(SettingsMessage(R.string.settings_preparing))

    fun showNoBrowserToast() = showToast(SettingsMessage(R.string.settings_no_browser))

    // 번호가 겹치지 않도록 이 화면의 토스트는 모두 여기서 띄운다.
    fun showToast(message: SettingsMessage) {
        lastToastId += 1
        toast.value = SettingsToast(lastToastId, message)
    }

    fun dismissToast(dismissedId: Long) {
        toast.update { current -> current?.takeUnless { it.id == dismissedId } }
    }

    // 창은 한 번에 하나만 연다. 두 행을 함께 눌러도 하나만 열리게 여는 함수마다 살핀다.
    private fun hasOpenWindow(): Boolean =
        deleteDialog.value != null || timePickerTime.value != null || isQuoteFontSheetOpen.value

    // 날짜는 구독할 때마다 다시 읽어, 화면에 돌아오면 해와 달이 바뀐 것을 반영한다.
    private fun recordCounts(): Flow<RecordCounts> = flow {
        val today = currentTime.today()
        emitAll(
            combine(
                bookRepository.observeFinishedCount(today.year),
                quoteRepository.observeQuoteCount(),
                quoteRepository.observeQuoteCount(YearMonth.from(today)),
                ::RecordCounts,
            ),
        )
    }

    private data class RecordCounts(
        val finishedBooks: Int,
        val quotes: Int,
        val monthlyQuotes: Int,
    )

    private data class OpenWindows(
        val deleteDialog: DeleteRecordsDialog?,
        val timePickerTime: LocalTime?,
        val isQuoteFontSheetOpen: Boolean,
    )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
