package com.project.inkling.ui.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * [style]로 그린 글 한 줄의 실제 높이(px).
 *
 * 글꼴 배율이 크면 큰 글자일수록 덜 커진다. 글은 줄 높이를 글자 크기의 비율로 늘리므로,
 * `lineHeight.toPx()`를 바로 쓰면 글의 줄과 어긋난다.
 */
internal fun Density.textLineHeightPx(style: TextStyle): Float =
    ceil(style.fontSize.toPx() * (style.lineHeight.value / style.fontSize.value))

/**
 * 글이 차지하는 높이를 [style]의 줄 높이에 맞춘다. 글에 바로 적용한다.
 *
 * bodySm과 captionSm은 글꼴의 원래 높이가 줄 높이보다 커서 0.3~1.3dp씩 더 차지한다. 여러 개를
 * 쌓으면 Figma와 1dp 넘게 어긋난다.
 */
internal fun Modifier.snapToLineHeight(style: TextStyle): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    val lineHeight = textLineHeightPx(style)
    val lineCount = (placeable.height / lineHeight).roundToInt().coerceAtLeast(1)
    val height = (lineHeight * lineCount).roundToInt()
    layout(placeable.width, height) {
        placeable.place(0, (height - placeable.height) / 2)
    }
}
