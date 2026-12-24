package com.project.inkling.ui.capture

import androidx.compose.runtime.Immutable

/**
 * 페이지 촬영 화면. 권한 없음과 인식 실패는 [sheet]로 나타낸다.
 *
 * @param isPageRecognized 글을 읽어 밑줄 긋기로 넘어가야 하는 상태. 넘어간 뒤 지운다.
 */
@Immutable
data class CaptureUiState(
    val book: SelectedBook? = null,
    val cameraPermission: CameraPermission = CameraPermission.UNKNOWN,
    val cameraStatus: CameraStatus = CameraStatus.STARTING,
    val hasFlash: Boolean = false,
    val isFlashOn: Boolean = false,
    val isRecognizing: Boolean = false,
    val sheet: CaptureSheetType? = null,
    val isPageRecognized: Boolean = false,
) {
    /** 권한이 없으면 눌러서 안내를 다시 볼 수 있다. */
    val isShutterEnabled: Boolean
        get() = !isRecognizing &&
            (cameraPermission == CameraPermission.DENIED || isCameraReady)

    val isCameraReady: Boolean
        get() = cameraPermission == CameraPermission.GRANTED && cameraStatus == CameraStatus.READY

    val isCameraFailed: Boolean
        get() = cameraPermission == CameraPermission.GRANTED && cameraStatus == CameraStatus.FAILED
}

enum class CaptureSheetType { NO_PERMISSION, RECOGNITION_FAILED }
