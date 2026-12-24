package com.project.inkling.ui.capture

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.SettingsRepository
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

class CaptureViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val recognizer: PageRecognizer,
    private val pageStore: RecognizedPageStore,
    bookRepository: BookRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val permission =
        savedStateHandle.getStateFlow(KEY_PERMISSION, CameraPermission.UNKNOWN.name)
    private val sheet = savedStateHandle.getStateFlow<String?>(KEY_SHEET, null)
    private val isFlashOn = savedStateHandle.getStateFlow(KEY_FLASH, false)

    // 진행 중인 일은 앱이 꺼지면 사라지므로 저장하지 않는다.
    private val progress = MutableStateFlow(Progress())
    private var recognition: Job? = null
    private var isPickerOpen = false

    val uiState: StateFlow<CaptureUiState> = combine(
        observeSelectedBook(
            bookRepository,
            settingsRepository,
            savedStateHandle.getStateFlow<String?>(KEY_BOOK, null),
        ),
        permission,
        sheet,
        isFlashOn,
        progress,
    ) { book, permissionName, sheetName, isFlashOn, progress ->
        CaptureUiState(
            book = book,
            cameraPermission = CameraPermission.valueOf(permissionName),
            cameraStatus = progress.cameraStatus,
            hasFlash = progress.hasFlash,
            isFlashOn = isFlashOn && progress.hasFlash,
            isRecognizing = progress.isRecognizing,
            sheet = sheetName?.let(CaptureSheetType::valueOf),
            isPageRecognized = progress.isPageRecognized,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CaptureUiState(),
    )

    // 거절로 바뀌면 안내 시트를 한 번 띄운다. 닫은 뒤에는 다시 띄우지 않는다.
    fun onCameraPermissionChanged(changed: CameraPermission) {
        if (changed == CameraPermission.UNKNOWN) return
        val previous = permission.value
        savedStateHandle[KEY_PERMISSION] = changed.name
        if (changed == CameraPermission.DENIED && previous != changed.name) {
            savedStateHandle[KEY_SHEET] = CaptureSheetType.NO_PERMISSION.name
        } else if (changed == CameraPermission.GRANTED &&
            sheet.value == CaptureSheetType.NO_PERMISSION.name
        ) {
            savedStateHandle[KEY_SHEET] = null
        }
    }

    fun onCameraStatusChanged(status: CameraStatus, hasFlash: Boolean) {
        progress.update { it.copy(cameraStatus = status, hasFlash = hasFlash) }
    }

    fun onFlashClick() {
        savedStateHandle[KEY_FLASH] = !isFlashOn.value
    }

    // 셔터를 누른다. 권한이 없으면 안내를 다시 띄운다.
    fun onShutterClick(takePhoto: suspend (isFlashOn: Boolean) -> PageImage) {
        when (CameraPermission.valueOf(permission.value)) {
            CameraPermission.DENIED ->
                savedStateHandle[KEY_SHEET] = CaptureSheetType.NO_PERMISSION.name
            CameraPermission.GRANTED -> {
                val isFlash = isFlashOn.value && progress.value.hasFlash
                recognize { takePhoto(isFlash) }
            }
            CameraPermission.UNKNOWN -> Unit
        }
    }

    // 사진 선택기를 열어도 되면 true다. 연달아 눌러도 한 번만 연다.
    fun onPickPhotoClick(): Boolean {
        if (isPickerOpen || progress.value.isRecognizing) return false
        isPickerOpen = true
        return true
    }

    // 고르지 않고 닫으면 아무 일도 하지 않는다.
    fun onPhotoPicked(loader: PhotoLoader?) {
        isPickerOpen = false
        if (loader != null) recognize(loader::load)
    }

    // 선택기에서 결과 없이 돌아와도 다시 누를 수 있게 한다.
    fun onScreenResumed() {
        isPickerOpen = false
    }

    // 닫기나 직접 입력으로 떠나기 전에 부른다. 늦게 끝난 인식이 화면을 옮기지 않는다.
    fun cancelRecognition() {
        recognition?.cancel()
        recognition = null
        progress.update { it.copy(isRecognizing = false, isPageRecognized = false) }
    }

    // 책 선택 시트에서 고른 책. null이면 앞서 고른 것을 그대로 둔다.
    fun onBookChosen(bookId: String?) {
        if (bookId != null) savedStateHandle[KEY_BOOK] = bookId
    }

    fun onPageRecognizedHandled() {
        progress.update { it.copy(isPageRecognized = false) }
    }

    fun onSheetDismissed() {
        savedStateHandle[KEY_SHEET] = null
    }

    private fun recognize(source: suspend () -> PageImage) {
        // 연달아 눌러도 한 번만 읽는다.
        if (recognition?.isActive == true) return
        progress.update { it.copy(isRecognizing = true) }
        savedStateHandle[KEY_SHEET] = null
        // 멈춤 없이 끝나는 일도 자기 자신을 알아보도록 등록한 뒤에 시작한다.
        val started = viewModelScope.launch(start = CoroutineStart.LAZY) {
            var image: PageImage? = null
            try {
                val captured = source()
                image = captured
                val page = recognizer.recognize(captured)
                ensureActive()
                if (page == null) {
                    showFailure()
                } else {
                    pageStore.put(page)
                    progress.update { it.copy(isPageRecognized = true) }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: CameraClosedException) {
                // 회전이나 앱 전환으로 끊긴 촬영은 처음 상태로 돌아간다.
            } catch (_: Exception) {
                showFailure()
            } catch (_: OutOfMemoryError) {
                showFailure()
            } finally {
                image?.release()
                // 취소한 뒤 새로 시작한 인식의 표시는 지우지 않는다.
                if (recognition === coroutineContext.job) {
                    progress.update { it.copy(isRecognizing = false) }
                }
            }
        }
        recognition = started
        started.start()
    }

    private fun showFailure() {
        savedStateHandle[KEY_SHEET] = CaptureSheetType.RECOGNITION_FAILED.name
    }

    private data class Progress(
        val cameraStatus: CameraStatus = CameraStatus.STARTING,
        val hasFlash: Boolean = false,
        val isRecognizing: Boolean = false,
        val isPageRecognized: Boolean = false,
    )

    private companion object {
        const val KEY_PERMISSION = "cameraPermission"
        const val KEY_SHEET = "sheet"
        const val KEY_BOOK = "bookId"
        const val KEY_FLASH = "isFlashOn"
    }
}
