package com.project.inkling.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** `Modifier.dropShadow(shape, InklingTheme.shadows.floating)`처럼 배경보다 먼저 적용한다. */
@Immutable
data class InklingShadows(
    // 테두리가 있는 흰 카드에 겹쳐 쓰므로 옅게 한다.
    val card: Shadow = Shadow(
        radius = 8.dp,
        color = Navy900.copy(alpha = 0.06f),
        offset = DpOffset(x = 0.dp, y = 2.dp),
    ),
    val floating: Shadow = Shadow(
        radius = 16.dp,
        color = Navy900.copy(alpha = 0.16f),
        offset = DpOffset(x = 0.dp, y = 4.dp),
    ),
    // 바텀시트는 화면 아래에 붙으므로 위쪽으로 퍼지게 한다.
    val sheet: Shadow = Shadow(
        radius = 24.dp,
        color = Navy900.copy(alpha = 0.12f),
        offset = DpOffset(x = 0.dp, y = (-4).dp),
    ),
)
