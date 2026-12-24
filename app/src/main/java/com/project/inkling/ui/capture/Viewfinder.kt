package com.project.inkling.ui.capture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 카메라 화면이 들어올 자리. [lineWidths]가 있으면 기울어진 견본 페이지를 그린다. */
@Composable
internal fun Viewfinder(lineWidths: List<Int>, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val pageColor = colors.surface.bookPage
    val lineColor = colors.surface.highlight
    val guideColor = colors.text.inverse
    val pageCorner = InklingTheme.shapes.xs.topStart
    Canvas(
        modifier = modifier
            .clip(InklingTheme.shapes.lg)
            .background(colors.bg.viewfinder),
    ) {
        if (lineWidths.isNotEmpty()) {
            val pageSize = Size(SamplePageWidth.toPx(), SamplePageHeight.toPx())
            val cornerRadius = CornerRadius(pageCorner.toPx(pageSize, this))
            drawSamplePage(lineWidths, pageColor, lineColor, cornerRadius)
        }
        drawFocusCorners(guideColor)
    }
}

/** Figma의 뷰파인더보다 작으면 비율을 지켜 줄인다. */
private fun DrawScope.drawSamplePage(
    lineWidths: List<Int>,
    pageColor: Color,
    lineColor: Color,
    cornerRadius: CornerRadius,
) {
    val pageSize = Size(SamplePageWidth.toPx(), SamplePageHeight.toPx())
    val scale = minOf(
        size.width / FigmaViewfinderWidth.toPx(),
        size.height / FigmaViewfinderHeight.toPx(),
        1f,
    )
    val topLeft = Offset(center.x - pageSize.width / 2, center.y - pageSize.height / 2)
    withTransform({
        scale(scale, scale, center)
        rotate(SAMPLE_PAGE_ROTATION, center)
    }) {
        drawRoundRect(pageColor, topLeft, pageSize, cornerRadius)
        val lineHeight = SampleLineHeight.toPx()
        lineWidths.forEachIndexed { index, lineWidth ->
            drawRoundRect(
                color = lineColor,
                topLeft = topLeft + Offset(
                    x = SampleLineStart.toPx(),
                    y = SampleLineTop.toPx() + index * (lineHeight + SampleLineGap.toPx()),
                ),
                size = Size(lineWidth.dp.toPx(), lineHeight),
                cornerRadius = cornerRadius,
            )
        }
    }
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

private const val SAMPLE_PAGE_ROTATION = 1f
private val FigmaViewfinderWidth = 350.dp
private val FigmaViewfinderHeight = 476.dp
private val SamplePageWidth = 260.dp
private val SamplePageHeight = 392.dp
private val SampleLineStart = 16.dp
private val SampleLineTop = 40.dp
private val SampleLineHeight = 8.dp
private val SampleLineGap = 16.dp
private val CornerInset = 18.dp
private val CornerWidth = 32.dp
private val CornerHeight = 30.dp
private val CornerStroke = 3.dp
