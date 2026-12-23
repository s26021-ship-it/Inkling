package com.project.inkling.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 화면의 방식을 바꾸는 세그먼트(사진으로 인식 / 직접 입력). */
@Composable
fun InklingSegmentedControl(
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
            minHeight = SegmentHeight,
            iconSize = SegmentIconSize,
            shape = InklingTheme.shapes.sm,
        ),
        selectedContentColor = InklingTheme.colors.text.primary,
        modifier = modifier,
    )
}

private val SegmentHeight = 40.dp
private val SegmentIconSize = 18.dp
