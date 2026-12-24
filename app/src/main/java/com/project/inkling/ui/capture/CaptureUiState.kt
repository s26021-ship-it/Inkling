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
    val isCameraAvailable: Boolean = true,
    val viewfinderLineWidths: List<Int> = emptyList(),
    val sheet: CaptureSheetType? = null,
    val isPageRecognized: Boolean = false,
)

enum class CaptureSheetType { NO_PERMISSION, RECOGNITION_FAILED }
