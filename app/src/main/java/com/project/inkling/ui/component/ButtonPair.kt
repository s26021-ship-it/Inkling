package com.project.inkling.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.project.inkling.ui.theme.InklingTheme

internal enum class ButtonPairStyle {
    /** 두 버튼이 폭을 똑같이 나눈다(다이얼로그, 시트). */
    EqualWidth,

    /** 왼쪽 버튼은 글자 폭, 오른쪽 버튼이 나머지를 채운다(하단 고정 바). */
    FillEnd,
}

/** 버튼 두 개를 나란히 두고, 글자가 한 줄에 들어가지 않으면 [end]를 위로 해 세로로 쌓는다. */
@Composable
internal fun ButtonPair(
    style: ButtonPairStyle,
    start: @Composable () -> Unit,
    end: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing.space8
    Layout(
        contents = listOf(start, end),
        modifier = modifier,
    ) { (startMeasurables, endMeasurables), constraints ->
        val startButton = startMeasurables.single()
        val endButton = endMeasurables.single()
        val gap = spacing.roundToPx()
        val startTextWidth = startButton.maxIntrinsicWidth(Constraints.Infinity)
        val endTextWidth = endButton.maxIntrinsicWidth(Constraints.Infinity)
        val totalWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            startTextWidth + gap + endTextWidth
        }

        if (fitsSideBySide(style, startTextWidth, endTextWidth, gap, totalWidth)) {
            val startWidth = when (style) {
                ButtonPairStyle.EqualWidth -> (totalWidth - gap) / 2
                ButtonPairStyle.FillEnd -> startTextWidth
            }
            val startPlaceable = startButton.measure(Constraints.fixedWidth(startWidth))
            val endPlaceable = endButton.measure(
                Constraints.fixedWidth(totalWidth - gap - startWidth),
            )
            val height = maxOf(startPlaceable.height, endPlaceable.height)
            layout(totalWidth, height) {
                startPlaceable.placeRelative(0, (height - startPlaceable.height) / 2)
                endPlaceable.placeRelative(startWidth + gap, (height - endPlaceable.height) / 2)
            }
        } else {
            val startPlaceable = startButton.measure(Constraints.fixedWidth(totalWidth))
            val endPlaceable = endButton.measure(Constraints.fixedWidth(totalWidth))
            layout(totalWidth, endPlaceable.height + gap + startPlaceable.height) {
                endPlaceable.placeRelative(0, 0)
                startPlaceable.placeRelative(0, endPlaceable.height + gap)
            }
        }
    }
}

internal fun fitsSideBySide(
    style: ButtonPairStyle,
    startTextWidth: Int,
    endTextWidth: Int,
    gap: Int,
    totalWidth: Int,
): Boolean = when (style) {
    ButtonPairStyle.EqualWidth -> maxOf(startTextWidth, endTextWidth) <= (totalWidth - gap) / 2
    ButtonPairStyle.FillEnd -> startTextWidth + gap + endTextWidth <= totalWidth
}
