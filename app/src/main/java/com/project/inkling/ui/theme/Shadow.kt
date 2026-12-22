package com.project.inkling.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** `Modifier.dropShadow(shape, InklingTheme.shadows.floating)`처럼 배경보다 먼저 적용한다. */
@Immutable
data class InklingShadows(
    // 근사: Figma 수치를 확인하지 못해 견본의 옅고 넓게 퍼진 모양에 맞췄다.
    val floating: Shadow = Shadow(
        radius = 24.dp,
        color = Navy900.copy(alpha = 0.16f),
        offset = DpOffset(x = 0.dp, y = 8.dp),
    ),
    // 근사: 바텀시트는 화면 아래에 붙으므로 위쪽으로 퍼지게 한다.
    val sheet: Shadow = Shadow(
        radius = 32.dp,
        color = Navy900.copy(alpha = 0.12f),
        offset = DpOffset(x = 0.dp, y = (-8).dp),
    ),
)
