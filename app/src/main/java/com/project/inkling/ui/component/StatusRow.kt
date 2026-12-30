package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/**
 * 독서 상태 시트와 책 목록의 정렬 시트에서 하나를 고르는 줄. 목록에 `Modifier.selectableGroup()`을 적용한다.
 *
 * [description]은 라벨 아래에 붙는 그 항목만의 안내다.
 */
@Composable
fun StatusRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.md)
            .background(if (selected) colors.surface.tint else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = StatusRowMinHeight)
            .padding(horizontal = spacing.space16, vertical = spacing.space8),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionCircle(selected)
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                color = colors.text.primary,
                style = (if (selected) typography.labelMd else typography.bodyMd).breakingAtSpaces(),
            )
        }
        if (description != null) {
            Text(
                text = description,
                modifier = Modifier.padding(start = SelectionCircleSize + spacing.space12),
                color = colors.text.secondary,
                style = typography.captionMd.breakingAtSpaces(),
            )
        }
    }
}

/** 고른 줄은 채운 원, 나머지는 빈 원. 골랐는지는 줄이 읽어 주므로 따로 읽지 않는다. */
@Composable
private fun SelectionCircle(selected: Boolean) {
    val colors = InklingTheme.colors
    val circle = InklingTheme.shapes.full
    Box(
        modifier = Modifier
            .size(SelectionCircleSize)
            .then(
                if (selected) {
                    Modifier.background(colors.action.primary, circle)
                } else {
                    Modifier.border(SelectionCircleBorderWidth, colors.text.secondary, circle)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(SelectionDotSize)
                    .background(colors.text.inverse, circle),
            )
        }
    }
}

private val StatusRowMinHeight = 52.dp
private val SelectionCircleSize = 20.dp
private val SelectionCircleBorderWidth = 1.5.dp
private val SelectionDotSize = 8.dp
