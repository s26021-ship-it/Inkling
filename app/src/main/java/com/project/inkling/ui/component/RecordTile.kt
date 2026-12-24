package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 홈의 "12권 / 올해 읽은 책" 같은 기록 한 칸. 누르면 그 목록으로 간다. */
@Composable
fun RecordTile(
    @DrawableRes icon: Int,
    count: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    Row(
        modifier = modifier
            .clip(InklingTheme.shapes.md)
            .background(colors.surface.tint)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = RecordTileMinHeight)
            .padding(spacing.space16),
        horizontalArrangement = Arrangement.spacedBy(spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(RecordIconSize),
            tint = colors.text.accent,
        )
        Column {
            Text(
                text = count,
                color = colors.text.primary,
                style = InklingTheme.typography.numberMd.breakingAtSpaces(),
            )
            Text(
                text = label,
                color = colors.text.secondary,
                style = InklingTheme.typography.captionMd.breakingAtSpaces(),
            )
        }
    }
}

private val RecordTileMinHeight = 76.dp
private val RecordIconSize = 24.dp
