package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

@Composable
fun InklingDivider(
    modifier: Modifier = Modifier,
    color: Color = InklingTheme.colors.border.default,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DividerThickness)
            .background(color),
    )
}

private val DividerThickness = 1.dp
