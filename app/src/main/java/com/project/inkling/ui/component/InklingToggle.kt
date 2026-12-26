package com.project.inkling.ui.component

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingColors
import com.project.inkling.ui.theme.InklingMotion
import com.project.inkling.ui.theme.InklingTheme

/**
 * 켜고 끄는 모습만 그린다. 누르는 영역은 행 전체이므로 [InklingToggleMenuRow]처럼
 * 이 컴포넌트를 담은 행에 `toggleable`을 적용한다.
 */
@Composable
fun InklingToggle(
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val outlineColor = InklingTheme.colors.text.secondary
    val transition = updateTransition(
        targetState = toggleLook(checked, enabled, InklingTheme.colors),
        label = "toggle",
    )
    val thumbStart by transition.animateDp({ toggleMotion() }, "thumbStart") { it.thumbStart }
    val thumbSize by transition.animateDp({ toggleMotion() }, "thumbSize") { it.thumbSize }
    val trackColor by transition.animateColor({ toggleMotion() }, "trackColor") { it.trackColor }
    val thumbColor by transition.animateColor({ toggleMotion() }, "thumbColor") { it.thumbColor }
    val outlineAlpha by transition.animateFloat({ toggleMotion() }, "outline") { it.outlineAlpha }

    Spacer(
        modifier
            .size(width = ToggleWidth, height = ToggleHeight)
            .drawBehind {
                drawRoundRect(trackColor, cornerRadius = CornerRadius(size.height / 2))
                val outlineWidth = ToggleOutlineWidth.toPx()
                drawRoundRect(
                    color = outlineColor,
                    topLeft = Offset(outlineWidth / 2, outlineWidth / 2),
                    size = Size(size.width - outlineWidth, size.height - outlineWidth),
                    cornerRadius = CornerRadius((size.height - outlineWidth) / 2),
                    style = Stroke(outlineWidth),
                    alpha = outlineAlpha,
                )
                val radius = thumbSize.toPx() / 2
                val centerFromStart = thumbStart.toPx() + radius
                val centerX = if (layoutDirection == LayoutDirection.Rtl) {
                    size.width - centerFromStart
                } else {
                    centerFromStart
                }
                drawCircle(thumbColor, radius, Offset(centerX, size.height / 2))
            },
    )
}

@Immutable
private data class ToggleLook(
    val trackColor: Color,
    val thumbColor: Color,
    val thumbSize: Dp,
    /** 글 방향의 시작 쪽 끝에서 손잡이까지의 거리 */
    val thumbStart: Dp,
    val outlineAlpha: Float,
)

private fun toggleLook(checked: Boolean, enabled: Boolean, colors: InklingColors): ToggleLook {
    val showsOutline = enabled && !checked
    val thumbSize = if (showsOutline) OutlinedThumbSize else FilledThumbSize
    val thumbInset = if (showsOutline) OutlinedThumbInset else FilledThumbInset
    return ToggleLook(
        trackColor = when {
            !enabled -> colors.action.disabled
            checked -> colors.action.primary
            else -> colors.bg.page
        },
        thumbColor = if (showsOutline) colors.text.secondary else colors.surface.card,
        thumbSize = thumbSize,
        thumbStart = if (checked) ToggleWidth - thumbInset - thumbSize else thumbInset,
        outlineAlpha = if (showsOutline) 1f else 0f,
    )
}

private fun <T> toggleMotion(): FiniteAnimationSpec<T> =
    tween(InklingMotion.SHORT, easing = InklingMotion.standard)

private val ToggleWidth = 48.dp
private val ToggleHeight = 28.dp
private val ToggleOutlineWidth = 2.dp
private val FilledThumbSize = 24.dp
private val FilledThumbInset = 2.dp
private val OutlinedThumbSize = 20.dp
private val OutlinedThumbInset = 6.dp
