package com.project.inkling.ui.capture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.theme.InklingTheme

/** 카메라 화면 자리. [preview] 위에 맞춤 선을 그리고, 읽는 중이면 덮어 알린다. */
@Composable
internal fun Viewfinder(
    isRecognizing: Boolean,
    isCameraFailed: Boolean,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit = {},
) {
    val colors = InklingTheme.colors
    val guideColor = colors.text.inverse
    Box(
        modifier = modifier
            .clip(InklingTheme.shapes.lg)
            .background(colors.bg.viewfinder),
    ) {
        preview()
        Canvas(Modifier.fillMaxSize()) { drawFocusCorners(guideColor) }
        when {
            isRecognizing -> ReadingOverlay()
            isCameraFailed -> CameraFailedMessage()
        }
    }
}

@Composable
private fun BoxScope.ReadingOverlay() {
    CenteredMessage(
        modifier = Modifier.background(InklingTheme.colors.bg.camera.copy(alpha = SCRIM_ALPHA)),
    ) {
        CircularProgressIndicator(color = InklingTheme.colors.text.inverse)
        MessageText(
            text = stringResource(R.string.capture_reading),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun BoxScope.CameraFailedMessage() {
    CenteredMessage(modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        MessageText(stringResource(R.string.capture_camera_failed))
        MessageText(stringResource(R.string.capture_camera_failed_description))
    }
}

@Composable
private fun BoxScope.CenteredMessage(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .matchParentSize()
            .then(modifier)
            // 낮은 창이나 큰 글자에서는 스크롤해 읽는다.
            .verticalScroll(rememberScrollState())
            .padding(InklingTheme.spacing.space24),
        verticalArrangement = Arrangement.spacedBy(
            InklingTheme.spacing.space12,
            Alignment.CenterVertically,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}

@Composable
private fun MessageText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = InklingTheme.colors.text.inverse,
        style = InklingTheme.typography.bodySm.breakingAtSpaces(),
        textAlign = TextAlign.Center,
    )
}

/** 페이지를 맞출 자리를 알려 주는 네 모서리 선. */
private fun DrawScope.drawFocusCorners(color: Color) {
    val inset = CornerInset.toPx()
    val horizontal = CornerWidth.toPx()
    val vertical = CornerHeight.toPx()
    val right = size.width - inset
    val bottom = size.height - inset
    val path = Path().apply {
        moveTo(inset, inset + vertical)
        lineTo(inset, inset)
        lineTo(inset + horizontal, inset)
        moveTo(right - horizontal, inset)
        lineTo(right, inset)
        lineTo(right, inset + vertical)
        moveTo(right, bottom - vertical)
        lineTo(right, bottom)
        lineTo(right - horizontal, bottom)
        moveTo(inset + horizontal, bottom)
        lineTo(inset, bottom)
        lineTo(inset, bottom - vertical)
    }
    drawPath(path, color, style = Stroke(width = CornerStroke.toPx(), cap = StrokeCap.Round))
}

private const val SCRIM_ALPHA = 0.72f
private val CornerInset = 18.dp
private val CornerWidth = 32.dp
private val CornerHeight = 30.dp
private val CornerStroke = 3.dp
