package com.project.inkling.ui.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 비어 있는 자리를 나타내는 1dp 점선. 일반 테두리처럼 안쪽에 그린다. */
internal fun Modifier.dashedBorder(
    color: Color,
    cornerRadius: Dp,
    dashLength: Dp,
): Modifier = drawWithContent {
    drawContent()
    val strokeWidth = DashedBorderWidth.toPx()
    val radius = cornerRadius.toPx() - strokeWidth / 2
    val dash = dashLength.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
        size = Size(size.width - strokeWidth, size.height - strokeWidth),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(
            width = strokeWidth,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
        ),
    )
}

private val DashedBorderWidth = 1.dp
