package com.project.inkling.ui.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 손으로 그은 듯한 장식선 곡선(dp). [points]는 시작점 뒤에 3차 곡선의 점이 세 개씩 이어진다.
 *
 * 폭은 그릴 길이에 맞춰 늘리고, 높낮이는 그대로 둔다.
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

/** [curve]를 [topLeft]에서 [width]만큼 긋는다. */
internal fun DrawScope.drawUnderlineCurve(
    curve: UnderlineCurve,
    topLeft: Offset,
    width: Float,
    color: Color,
) {
    val path = curve.toPath(width, density)
    path.translate(topLeft)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = curve.strokeWidth.toPx(), cap = StrokeCap.Round),
    )
}

private const val POINTS_PER_CURVE = 6

internal val ShortUnderlineCurve = UnderlineCurve(
    56f, 1.8.dp,
    0f, 0.4906f,
    8f, -0.7094f, 16f, 1.2906f, 25f, 0.2906f,
    34f, -0.7094f, 43f, 1.2906f, 56f, 0.0906f,
)
