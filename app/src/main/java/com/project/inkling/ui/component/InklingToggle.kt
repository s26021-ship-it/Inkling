package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    val colors = InklingTheme.colors
    val shape = InklingTheme.shapes.full
    val showsOutline = enabled && !checked
    val trackColor = when {
        !enabled -> colors.action.disabled
        checked -> colors.action.primary
        else -> colors.bg.page
    }
    val thumbSize = if (showsOutline) OutlinedThumbSize else FilledThumbSize
    val thumbInset = if (showsOutline) OutlinedThumbInset else FilledThumbInset

    Box(
        modifier = modifier
            .size(width = ToggleWidth, height = ToggleHeight)
            .background(trackColor, shape)
            .then(
                if (showsOutline) {
                    Modifier.border(ToggleOutlineWidth, colors.text.secondary, shape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = if (checked) -thumbInset else thumbInset)
                .size(thumbSize)
                .background(
                    color = if (showsOutline) colors.text.secondary else colors.surface.card,
                    shape = CircleShape,
                ),
        )
    }
}

private val ToggleWidth = 48.dp
private val ToggleHeight = 28.dp
private val ToggleOutlineWidth = 2.dp
private val FilledThumbSize = 24.dp
private val FilledThumbInset = 2.dp
private val OutlinedThumbSize = 20.dp
private val OutlinedThumbInset = 6.dp
