package com.project.inkling.ui.capture

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * 페이지 촬영. 카메라 권한은 들어올 때 묻는다.
 *
 * @param onPageRecognized 찍거나 고른 사진에서 글을 읽었을 때 밑줄 긋기로 간다.
 * @param selectedBookId 책 선택 시트에서 고른 책. 없으면 마지막에 고른 책을 보인다.
 */
@Composable
fun CaptureRoute(
    onClose: () -> Unit,
    onPageRecognized: () -> Unit,
    onChooseBook: () -> Unit,
    onManualInput: () -> Unit,
    modifier: Modifier = Modifier,
    selectedBookId: String? = null,
    platform: CapturePlatform = AndroidCapturePlatform,
    viewModel: CaptureViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val access = platform.rememberCameraAccess()
    val camera = platform.rememberCamera()
    val openPhotoPicker = platform.rememberPhotoPicker(viewModel::onPhotoPicked)

    LaunchedEffect(selectedBookId) {
        viewModel.onBookChosen(selectedBookId)
    }
    LaunchedEffect(access.permission) {
        viewModel.onCameraPermissionChanged(access.permission)
    }
    LaunchedEffect(camera, camera.status, camera.hasFlash) {
        viewModel.onCameraStatusChanged(camera.status, camera.hasFlash)
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.onScreenResumed()
        onPauseOrDispose {}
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
            onClose = {
                viewModel.cancelRecognition()
                onClose()
            },
            onFlashClick = viewModel::onFlashClick,
            onShutterClick = { viewModel.onShutterClick(camera::takePhoto) },
            onPickPhotoClick = {
                if (viewModel.onPickPhotoClick()) openPhotoPicker()
            },
            onChooseBook = onChooseBook,
            onManualInput = {
                viewModel.cancelRecognition()
                onManualInput()
            },
            onOpenSettings = access.openSettings,
            onSheetDismissed = viewModel::onSheetDismissed,
        ),
        modifier = modifier,
        cameraPreview = {
            if (access.permission == CameraPermission.GRANTED) {
                camera.Preview(Modifier.fillMaxSize())
            }
        },
    )
}
