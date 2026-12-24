package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 독서 상태를 고르는 시트의 한 줄. 목록에 `Modifier.selectableGroup()`을 적용한다. */
@Composable
fun StatusRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    val spacing = InklingTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.md)
            .background(if (selected) colors.surface.tint else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = StatusRowMinHeight)
            .padding(horizontal = spacing.space16, vertical = spacing.space4),
        horizontalArrangement = Arrangement.spacedBy(spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = colors.text.primary,
            style = (if (selected) typography.labelMd else typography.bodyMd).breakingAtSpaces(),
        )
        if (selected) {
            Icon(
                painter = painterResource(InklingIcons.Check),
                contentDescription = null,
                modifier = Modifier.size(StatusCheckIconSize),
                tint = colors.text.primary,
            )
        }
    }
}

private val StatusRowMinHeight = 52.dp
private val StatusCheckIconSize = 20.dp
