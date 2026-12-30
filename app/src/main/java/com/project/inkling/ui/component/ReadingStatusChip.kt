package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 책 상세의 독서 상태 버튼. 보이는 높이는 36dp이고 누르는 영역은 48dp다. */
@Composable
fun ReadingStatusChip(
    statusLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    // 화면에는 "독서 상태"라는 라벨이 없어 읽을 때만 붙인다.
    val description = stringResource(R.string.reading_status_description, statusLabel)
    Row(
        modifier = modifier
            .clip(InklingTheme.shapes.full)
            .background(colors.action.primary)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = colors.text.inverse),
                onClickLabel = stringResource(R.string.reading_status_change_action),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .heightIn(min = StatusChipMinHeight)
            .padding(
                start = spacing.space16,
                top = spacing.space4,
                end = spacing.space12,
                bottom = spacing.space4,
            ),
        horizontalArrangement = Arrangement.spacedBy(spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = statusLabel,
            modifier = Modifier.weight(1f, fill = false),
            color = colors.text.inverse,
            style = InklingTheme.typography.labelSmBold.breakingAtSpaces(),
        )
        Icon(
            painter = painterResource(InklingIcons.Down),
            contentDescription = null,
            modifier = Modifier.size(StatusIconSize),
            tint = colors.text.inverse,
        )
    }
}

private val StatusChipMinHeight = 36.dp
private val StatusIconSize = 16.dp
