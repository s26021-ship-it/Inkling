package com.project.inkling.ui.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 손으로 그은 듯한 밑줄 곡선(dp). [points]는 시작점 뒤에 3차 곡선의 점이 세 개씩 이어진다.
 *
 * 폭은 글에 맞춰 늘리고, 높낮이는 그대로 둔다.
 */
internal class UnderlineCurve(
    val width: Float,
    val strokeWidth: Dp,
    private vararg val points: Float,
) {
    fun toPath(targetWidth: Float, density: Float): Path = Path().apply {
        val scaleX = targetWidth / width
        moveTo(points[0] * scaleX, points[1] * density)
        for (index in 2 until points.size step POINTS_PER_CURVE) {
            cubicTo(
                points[index] * scaleX,
                points[index + 1] * density,
                points[index + 2] * scaleX,
                points[index + 3] * density,
                points[index + 4] * scaleX,
                points[index + 5] * density,
            )
        }
    }
}

/** [curve]를 [topLeft]에서 [width]만큼 긋는다. [progress]가 1보다 작으면 왼쪽부터 그 비율까지만 긋는다. */
internal fun DrawScope.drawUnderlineCurve(
    curve: UnderlineCurve,
    topLeft: Offset,
    width: Float,
    color: Color,
    progress: Float = 1f,
) {
    val wholePath = curve.toPath(width, density)
    val path = if (progress < 1f) wholePath.firstPart(progress) else wholePath
    path.translate(topLeft)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = curve.strokeWidth.toPx(), cap = StrokeCap.Round),
    )
}

private fun Path.firstPart(fraction: Float): Path {
    val measure = PathMeasure()
    measure.setPath(this, forceClosed = false)
    return Path().also { part ->
        measure.getSegment(0f, measure.length * fraction, part, startWithMoveTo = true)
    }
}

/**
 * 줄마다 글자 폭에 맞춰 밑줄을 긋는다. 빈 줄에는 긋지 않는다.
 *
 * [progress]는 전체를 얼마나 그었는지(0~1)이다. 첫 줄부터 차례로 긋는다.
 */
internal fun DrawScope.drawQuoteUnderlines(
    textLayout: TextLayoutResult,
    appearance: UnderlinedQuoteAppearance,
    progress: Float = 1f,
) {
    val overhang = appearance.underlineOverhang.toPx()
    fun leftOf(line: Int) = textLayout.getLineLeft(line)
    fun rightOf(line: Int) =
        textLayout.getLineRight(line).coerceAtMost(textLayout.size.width.toFloat())
    val writtenLines = (0 until textLayout.lineCount).filter { rightOf(it) > leftOf(it) }
    writtenLines.forEachIndexed { order, line ->
        val lineProgress = (progress * writtenLines.size - order).coerceIn(0f, 1f)
        // 0만큼 그어도 둥근 끝이 점으로 남는다.
        if (lineProgress > 0f) {
            val left = leftOf(line)
            val right = rightOf(line)
            val lineTop = textLayout.getLineTop(line)
            val lineHeight = textLayout.getLineBottom(line) - lineTop
            drawUnderlineCurve(
                curve = appearance.curve,
                topLeft = Offset(
                    x = left - overhang,
                    // 글꼴 배율로 줄이 커져도 글자 바로 아래에 오도록 줄 높이의 비율로 정한다.
                    y = lineTop + lineHeight * appearance.underlinePosition,
                ),
                width = right - left + overhang * 2,
                color = appearance.underlineColor,
                progress = lineProgress,
            )
        }
    }
}

private const val POINTS_PER_CURVE = 6

internal val WideUnderlineCurve = UnderlineCurve(
    303f, 1.8.dp,
    0f, 0.7508f,
    35.5346f, -0.4492f, 75.2070f, 1.3508f, 120.9828f, 0.5508f,
    166.7586f, -0.2492f, 206.4310f, 1.5508f, 243.0516f, 0.5508f,
    279.6723f, -0.4492f, 288.8274f, 0.0508f, 303f, 0.9508f,
)

internal val CardUnderlineCurve = UnderlineCurve(
    297f, 1.5.dp,
    0f, 0.3856f,
    89.1f, -1.1144f, 193.05f, 2.3856f, 297f, 0.3856f,
)

internal val ShortUnderlineCurve = UnderlineCurve(
    56f, 1.8.dp,
    0f, 0.4906f,
    8f, -0.7094f, 16f, 1.2906f, 25f, 0.2906f,
    34f, -0.7094f, 43f, 1.2906f, 56f, 0.0906f,
)
