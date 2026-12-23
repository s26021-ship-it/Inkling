package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.project.inkling.ui.theme.InklingTheme

/** [InklingSegmentedControl]과 [InklingToolButtonGroup]의 한 칸. */
@Immutable
data class InklingOption(
    val label: String,
    @param:DrawableRes val icon: Int,
)

/** 옅은 바탕 위에서 하나만 고르는 같은 폭의 칸들. 글자가 커져 줄이 바뀌면 모든 칸의 높이가 함께 늘어난다. */
@Composable
internal fun InklingOptionRow(
    options: List<InklingOption>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    metrics: InklingOptionMetrics,
    selectedContentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(InklingTheme.colors.surface.tint, InklingTheme.shapes.md)
            .padding(InklingTheme.spacing.space4)
            .height(IntrinsicSize.Min)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            InklingOptionCell(
                option = option,
                selected = index == selectedIndex,
                onClick = { onOptionSelected(index) },
                metrics = metrics,
                selectedContentColor = selectedContentColor,
            )
        }
    }
}

@Composable
private fun RowScope.InklingOptionCell(
    option: InklingOption,
    selected: Boolean,
    onClick: () -> Unit,
    metrics: InklingOptionMetrics,
    selectedContentColor: Color,
) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    val contentColor = if (selected) selectedContentColor else colors.text.secondary

    Row(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .heightIn(min = metrics.minHeight)
            .clip(metrics.shape)
            .background(if (selected) colors.surface.card else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = InklingTheme.spacing.space4),
        horizontalArrangement = Arrangement.spacedBy(
            space = InklingTheme.spacing.space8,
            alignment = Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(option.icon),
            contentDescription = null,
            modifier = Modifier.size(metrics.iconSize),
            tint = contentColor,
        )
        Text(
            text = option.label,
            color = contentColor,
            style = (if (selected) typography.labelSmBold else typography.labelSm)
                .breakingAtSpaces(),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Immutable
internal data class InklingOptionMetrics(
    val minHeight: Dp,
    val iconSize: Dp,
    val shape: Shape,
)
