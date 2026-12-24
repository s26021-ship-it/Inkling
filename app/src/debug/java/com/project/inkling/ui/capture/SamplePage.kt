package com.project.inkling.ui.capture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.capture.LineJoiner.PARAGRAPH
import com.project.inkling.ui.capture.LineJoiner.WITHIN_WORD
import com.project.inkling.ui.theme.InklingTheme

/** Preview와 테스트에서 카메라 자리에 그리는 Figma의 기울어진 견본 페이지. */
@Composable
internal fun SampleViewfinderPage(modifier: Modifier = Modifier) {
    val pageColor = InklingTheme.colors.surface.bookPage
    val lineColor = InklingTheme.colors.surface.highlight
    val pageCorner = InklingTheme.shapes.xs.topStart
    Canvas(modifier.fillMaxSize()) {
        val pageSize = Size(SamplePageWidth.toPx(), SamplePageHeight.toPx())
        val cornerRadius = CornerRadius(pageCorner.toPx(pageSize, this))
        drawSamplePage(SampleViewfinderLineWidths, pageColor, lineColor, cornerRadius)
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

private const val SAMPLE_PAGE_ROTATION = 1f
private val FigmaViewfinderWidth = 350.dp
private val FigmaViewfinderHeight = 476.dp
private val SamplePageWidth = 260.dp
private val SamplePageHeight = 392.dp
private val SampleLineStart = 16.dp
private val SampleLineTop = 40.dp
private val SampleLineHeight = 8.dp
private val SampleLineGap = 16.dp

internal val SampleViewfinderLineWidths =
    listOf(228, 228, 221, 221, 128, 221, 217, 228, 228, 128, 221, 219, 214, 137)

internal val SamplePage = BookPage(
    lines = listOf(
        PageLine("그는 오래도록 창밖을 바라보았다. 바람이"),
        PageLine("불 때마다 나뭇잎은 서로 다른 방향으로"),
        PageLine("흔들렸고, 그 모습이 꼭 그의 마음 같았다."),
        PageLine("네 장미를 그토록 소중하게 만든 건 네가"),
        PageLine("장미에게 들인 시간이야.", PARAGRAPH),
        PageLine("그 문장을 읽은 날, 그는 처음으로 무언가를"),
        PageLine("오래 돌보고 싶다고 생각했다. 그것이 무엇", WITHIN_WORD),
        PageLine("인지는 아직 알 수 없었지만, 분명 오래전", WITHIN_WORD),
        PageLine("부터 그를 감싸고 있던 것이었다."),
    ),
    pageNumber = 92,
)
