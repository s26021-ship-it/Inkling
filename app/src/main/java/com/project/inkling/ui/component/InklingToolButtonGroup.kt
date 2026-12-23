package com.project.inkling.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 밑줄 긋기 도구(형광펜 / 지우개)를 고르는 도구 버튼 묶음. */
@Composable
fun InklingToolButtonGroup(
    options: List<InklingOption>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    InklingOptionRow(
        options = options,
        selectedIndex = selectedIndex,
        onOptionSelected = onOptionSelected,
        metrics = InklingOptionMetrics(
            minHeight = ToolButtonHeight,
            iconSize = ToolButtonIconSize,
            shape = InklingTheme.shapes.md,
        ),
        selectedContentColor = InklingTheme.colors.text.brand,
        modifier = modifier,
    )
}

private val ToolButtonHeight = 44.dp
private val ToolButtonIconSize = 20.dp
