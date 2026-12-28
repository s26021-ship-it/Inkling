package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 홈의 "12권 / 올해 읽은 책" 같은 기록 한 칸. 누르면 그 목록으로 간다.
 *
 * 홈이 두 칸의 높이를 IntrinsicSize로 맞추므로 안에 BoxWithConstraints를 쓰면 앱이 죽는다.
 */
@Composable
fun RecordTile(
    @DrawableRes icon: Int,
    count: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    val isLargeFont = isLargeFontScale()
    val tileModifier = modifier
        .cardSurface()
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = if (isLargeFont) LargeFontTileMinHeight else RecordTileMinHeight)
        .padding(spacing.space16)
    if (isLargeFont) {
        Row(
            modifier = tileModifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecordBadge(icon)
            RecordText(
                count = count,
                label = label,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = spacing.space12, end = spacing.space8),
            )
            ForwardIcon()
        }
    } else {
        Column(
            modifier = tileModifier,
            verticalArrangement = Arrangement.spacedBy(spacing.space12),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RecordBadge(icon)
                Spacer(Modifier.weight(1f))
                ForwardIcon()
            }
            RecordText(count = count, label = label)
        }
    }
}

@Composable
private fun RecordBadge(@DrawableRes icon: Int) {
    val colors = InklingTheme.colors
    Box(
        modifier = Modifier
            .size(RecordBadgeSize)
            .background(colors.surface.selected, InklingTheme.shapes.full),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(RecordIconSize),
            tint = colors.text.brand,
        )
    }
}

@Composable
private fun RecordText(count: String, label: String, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    Column(modifier) {
        Text(
            text = count,
            modifier = Modifier.snapToLineHeight(typography.numberRating),
            color = colors.text.primary,
            style = typography.numberRating.breakingAtSpaces(),
        )
        Text(
            text = label,
            color = colors.text.secondary,
            style = typography.captionMd.breakingAtSpaces(),
        )
    }
}

@Composable
private fun ForwardIcon() {
    Icon(
        painter = painterResource(InklingIcons.Forward),
        contentDescription = null,
        modifier = Modifier.size(RecordIconSize),
        tint = InklingTheme.colors.text.secondary,
    )
}

private val RecordTileMinHeight = 136.dp
private val LargeFontTileMinHeight = 76.dp
private val RecordBadgeSize = 40.dp
private val RecordIconSize = 20.dp
