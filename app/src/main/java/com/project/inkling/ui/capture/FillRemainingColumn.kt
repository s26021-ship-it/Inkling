package com.project.inkling.ui.capture

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * [filling]이 [rest]가 쓰고 남은 높이를 채운다. 남는 높이가 [minFillingHeight]보다 작으면
 * 그 높이를 지키고 전체를 스크롤한다. 다만 [rest]의 첫 항목이 첫 화면에 보이도록
 * [floorFillingHeight]까지는 낮춘다.
 */
@Composable
internal fun FillRemainingColumn(
    minFillingHeight: Dp,
    modifier: Modifier = Modifier,
    floorFillingHeight: Dp = minFillingHeight,
    scrollState: ScrollState = rememberScrollState(),
    filling: @Composable () -> Unit,
    rest: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        val availableHeight = constraints.maxHeight
        Layout(
            contents = listOf(filling, rest),
            modifier = Modifier.verticalScroll(scrollState),
        ) { (fillingMeasurables, restMeasurables), layoutConstraints ->
            val width = layoutConstraints.maxWidth
            val restPlaceables = restMeasurables.map { measurable ->
                measurable.measure(Constraints(minWidth = width, maxWidth = width))
            }
            val restHeight = restPlaceables.sumOf { it.height }
            val firstRestHeight = restPlaceables.firstOrNull()?.height ?: 0
            val requiredHeight = minOf(
                minFillingHeight.roundToPx(),
                maxOf(floorFillingHeight.roundToPx(), availableHeight - firstRestHeight),
            )
            val fillingHeight = maxOf(requiredHeight, availableHeight - restHeight)
            val fillingPlaceable = fillingMeasurables.single()
                .measure(Constraints.fixed(width, fillingHeight))
            layout(width, fillingHeight + restHeight) {
                fillingPlaceable.place(0, 0)
                var top = fillingHeight
                restPlaceables.forEach { placeable ->
                    placeable.place(0, top)
                    top += placeable.height
                }
            }
        }
    }
}
