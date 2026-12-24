package com.project.inkling.ui.capture

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CaptureViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val captureSource: CaptureSource,
    bookRepository: BookRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val isCameraAvailable = savedStateHandle.getStateFlow(KEY_CAMERA_AVAILABLE, true)
    private val sheet = savedStateHandle.getStateFlow<String?>(KEY_SHEET, null)
    private val isPageRecognized = savedStateHandle.getStateFlow(KEY_RECOGNIZED, false)
    private var recognition: Job? = null

    val uiState: StateFlow<CaptureUiState> = combine(
        observeSelectedBook(
            bookRepository,
            settingsRepository,
            savedStateHandle.getStateFlow<String?>(KEY_BOOK, null),
        ),
        isCameraAvailable,
        sheet,
        isPageRecognized,
    ) { book, isAvailable, sheetName, isRecognized ->
        CaptureUiState(
            book = book,
            isCameraAvailable = isAvailable,
            viewfinderLineWidths = if (isAvailable) captureSource.viewfinderLineWidths else emptyList(),
            sheet = sheetName?.let(CaptureSheetType::valueOf),
            isPageRecognized = isRecognized,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CaptureUiState(),
    )

    // 카메라를 쓸 수 없는 상태로 바뀌면 안내 시트를 한 번 띄운다. 닫은 뒤에는 다시 띄우지 않는다.
    fun onCameraAvailabilityChanged(isAvailable: Boolean) {
        val wasAvailable = isCameraAvailable.value
        savedStateHandle[KEY_CAMERA_AVAILABLE] = isAvailable
        if (wasAvailable && !isAvailable) {
            savedStateHandle[KEY_SHEET] = CaptureSheetType.NO_PERMISSION.name
        } else if (isAvailable && sheet.value == CaptureSheetType.NO_PERMISSION.name) {
            savedStateHandle[KEY_SHEET] = null
        }
    }

    // 셔터를 누른다. 카메라를 쓸 수 없으면 권한 안내를 다시 띄운다.
    fun onShutterClick() {
        if (isCameraAvailable.value) {
            recognize()
        } else {
            savedStateHandle[KEY_SHEET] = CaptureSheetType.NO_PERMISSION.name
        }
    }

    // 사진 고르기는 카메라 권한과 상관없다.
    fun onPickPhotoClick() = recognize()

    // 책 선택 시트에서 고른 책. null이면 앞서 고른 것을 그대로 둔다.
    fun onBookChosen(bookId: String?) {
        if (bookId != null) savedStateHandle[KEY_BOOK] = bookId
    }

    fun onPageRecognizedHandled() {
        savedStateHandle[KEY_RECOGNIZED] = false
    }

    fun onSheetDismissed() {
        savedStateHandle[KEY_SHEET] = null
    }

    private fun recognize() {
        // 연달아 눌러도 한 번만 읽는다.
        if (recognition?.isActive == true) return
        recognition = viewModelScope.launch {
            if (captureSource.recognizedPage() != null) {
                savedStateHandle[KEY_RECOGNIZED] = true
            } else {
                savedStateHandle[KEY_SHEET] = CaptureSheetType.RECOGNITION_FAILED.name
            }
        }
    }

    private companion object {
        const val KEY_CAMERA_AVAILABLE = "isCameraAvailable"
        const val KEY_SHEET = "sheet"
        const val KEY_BOOK = "bookId"
        const val KEY_RECOGNIZED = "isPageRecognized"
    }
}
