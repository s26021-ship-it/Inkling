package com.project.inkling.ui.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/** 누르는 영역이 보이는 배치를 늘리지 않도록 배치 높이만 [height]로 줄이고, 넘친 만큼 위아래로 나눈다. */
internal fun Modifier.reportHeight(height: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
    )
    val reportedHeight = height.roundToPx()
    layout(placeable.width, reportedHeight) {
        placeable.place(0, (reportedHeight - placeable.height) / 2)
    }
}

/** [reportHeight]처럼 폭과 높이를 모두 [size]로 줄이고, 넘친 만큼 네 방향으로 고르게 나눈다. */
internal fun Modifier.reportSize(size: Dp): Modifier = layout { measurable, _ ->
    val placeable = measurable.measure(Constraints())
    val reportedSize = size.roundToPx()
    layout(reportedSize, reportedSize) {
        placeable.place(
            x = (reportedSize - placeable.width) / 2,
            y = (reportedSize - placeable.height) / 2,
        )
    }
}
