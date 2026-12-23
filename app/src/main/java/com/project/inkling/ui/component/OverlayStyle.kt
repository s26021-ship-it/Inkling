package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import com.project.inkling.ui.theme.InklingTheme

/** 시트와 다이얼로그 뒤를 가리는 색. */
internal val OverlayScrimColor: Color
    @Composable get() = InklingTheme.colors.bg.camera.copy(alpha = SCRIM_ALPHA)

/** 화면 위에 떠 있는 면. 그림자가 배경에 가리지 않도록 먼저 그린다. */
internal fun Modifier.floatingSurface(color: Color, shape: Shape, shadow: Shadow): Modifier = this
    .dropShadow(shape, shadow)
    .background(color, shape)

/** 면 안을 누른 것이 바깥의 닫기로 전달되지 않게 한다. */
internal fun Modifier.blockOutsideTap(): Modifier = pointerInput(Unit) { detectTapGestures {} }

private const val SCRIM_ALPHA = 0.48f
