package com.project.inkling.ui.capture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/**
 * 페이지 촬영.
 *
 * @param onPageRecognized 셔터나 사진 고르기로 글을 읽었을 때 밑줄 긋기로 간다.
 * @param selectedBookId 책 선택 시트에서 고른 책. 없으면 마지막에 고른 책을 보인다.
 * @param isCameraAvailable 카메라를 쓸 수 있는지. 권한은 여기서 묻지 않는다.
 */
@Composable
fun CaptureRoute(
    onClose: () -> Unit,
    onPageRecognized: () -> Unit,
    onChooseBook: () -> Unit,
    onManualInput: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isCameraAvailable: Boolean = true,
    selectedBookId: String? = null,
    viewModel: CaptureViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(selectedBookId) {
        viewModel.onBookChosen(selectedBookId)
    }
    LaunchedEffect(isCameraAvailable) {
        viewModel.onCameraAvailabilityChanged(isCameraAvailable)
    }
    LaunchedEffect(uiState.isPageRecognized) {
        if (uiState.isPageRecognized) {
            viewModel.onPageRecognizedHandled()
            onPageRecognized()
        }
    }

    CaptureScreen(
        uiState = uiState,
        actions = CaptureActions(
            onClose = onClose,
            // 플래시는 카메라를 붙일 때 동작한다.
            onFlashClick = {},
            onShutterClick = viewModel::onShutterClick,
            onPickPhotoClick = viewModel::onPickPhotoClick,
            onChooseBook = onChooseBook,
            onManualInput = onManualInput,
            onOpenSettings = onOpenSettings,
            onSheetDismissed = viewModel::onSheetDismissed,
        ),
        modifier = modifier,
    )
}
