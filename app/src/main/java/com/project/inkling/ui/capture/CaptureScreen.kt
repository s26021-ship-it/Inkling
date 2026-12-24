package com.project.inkling.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.InklingDarkTopBar
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.isShortWindow
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Immutable
data class CaptureActions(
    val onClose: () -> Unit = {},
    val onFlashClick: () -> Unit = {},
    val onShutterClick: () -> Unit = {},
    val onPickPhotoClick: () -> Unit = {},
    val onChooseBook: () -> Unit = {},
    val onManualInput: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onSheetDismissed: () -> Unit = {},
)

@Composable
fun CaptureScreen(
    uiState: CaptureUiState,
    actions: CaptureActions,
    modifier: Modifier = Modifier,
    cameraPreview: @Composable () -> Unit = {},
) {
    LightSystemBarIconsEffect()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(InklingTheme.colors.bg.camera),
    ) {
        InklingDarkTopBar(
            title = stringResource(R.string.capture_title),
            navigationIcon = {
                InklingIconButton(
                    icon = InklingIcons.Close,
                    contentDescription = stringResource(R.string.close),
                    onClick = actions.onClose,
                    tint = InklingTheme.colors.text.inverse,
                )
            },
            trailing = {
                FlashButton(
                    isOn = uiState.isFlashOn,
                    isEnabled = uiState.hasFlash && uiState.isCameraReady && !uiState.isRecognizing,
                    onClick = actions.onFlashClick,
                )
            },
        )
        CaptureBody(
            uiState = uiState,
            actions = actions,
            cameraPreview = cameraPreview,
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                    ),
                )
                .inklingContentWidth(),
        )
    }
    uiState.sheet?.let { type -> CaptureSheet(type, actions) }
}

@Composable
private fun CaptureBody(
    uiState: CaptureUiState,
    actions: CaptureActions,
    cameraPreview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    FillRemainingColumn(
        minFillingHeight = if (isShortWindow()) ShortViewfinderMinHeight else ViewfinderMinHeight,
        modifier = modifier,
        filling = {
            Viewfinder(
                isRecognizing = uiState.isRecognizing,
                isCameraFailed = uiState.isCameraFailed,
                preview = cameraPreview,
                modifier = Modifier.padding(
                    start = spacing.space20,
                    top = spacing.space8,
                    end = spacing.space20,
                ),
            )
        },
        rest = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.space20),
            ) {
                Spacer(Modifier.height(spacing.space16))
                val guideStyle = InklingTheme.typography.bodySm
                Text(
                    text = stringResource(R.string.capture_guide),
                    modifier = Modifier
                        .fillMaxWidth()
                        .snapToLineHeight(guideStyle),
                    color = InklingTheme.colors.text.inverse,
                    style = guideStyle.breakingAtSpaces(),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(spacing.space16))
                CaptureControlRow(
                    book = uiState.book,
                    isShutterEnabled = uiState.isShutterEnabled,
                    isEnabled = !uiState.isRecognizing,
                    onPickPhotoClick = actions.onPickPhotoClick,
                    onShutterClick = actions.onShutterClick,
                    onChooseBook = actions.onChooseBook,
                )
                Spacer(Modifier.height(spacing.space16))
                ManualInputButton(onClick = actions.onManualInput)
                Spacer(Modifier.height(BodyBottomPadding))
            }
        },
    )
}

private val ViewfinderMinHeight = 240.dp
private val ShortViewfinderMinHeight = 120.dp

// Figma 844dp 화면에서 뷰파인더가 476dp가 되는 아래 여백
private val BodyBottomPadding = 18.dp
