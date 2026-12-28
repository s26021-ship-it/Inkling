package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 옅은 그림자와 테두리가 있는 흰 카드. 물결이 모서리 밖으로 나가지 않도록 누르기는 이 뒤에 붙인다. */
@Composable
internal fun Modifier.cardSurface(shape: Shape = InklingTheme.shapes.lg): Modifier {
    val colors = InklingTheme.colors
    return this
        .dropShadow(shape, InklingTheme.shadows.card)
        .clip(shape)
        .background(colors.surface.card)
        .border(CardBorderWidth, colors.border.default, shape)
}

private val CardBorderWidth = 1.dp
