package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/**
 * 제목과 오른쪽 동작의 기준선을 맞춘다. 글자가 커지면 제목이 줄을 바꾸고 동작은 그대로 남는다.
 *
 * [onActionClick]이 없으면 [actionText]는 누를 수 없는 안내 글이다.
 */
@Composable
fun InklingSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    @DrawableRes actionIcon: Int? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
    ) {
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .alignByBaseline()
                .semantics { heading() },
            color = InklingTheme.colors.text.primary,
            style = InklingTheme.typography.titleSection.breakingAtSpaces(),
        )
        if (actionText != null) {
            SectionAction(
                text = actionText,
                onClick = onActionClick,
                icon = actionIcon,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

// 줄 높이가 제목보다 작아야 섹션 높이가 늘지 않는다. 누르는 영역은 Compose가 48dp로 넓힌다.
@Composable
private fun SectionAction(
    text: String,
    onClick: (() -> Unit)?,
    @DrawableRes icon: Int?,
    modifier: Modifier = Modifier,
) {
    val contentColor = InklingTheme.colors.text.accent
    Row(
        modifier = modifier.optionalClick(InklingTheme.shapes.xs, onClick),
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(SectionActionIconSize),
                tint = contentColor,
            )
        }
        Text(
            text = text,
            color = contentColor,
            style = InklingTheme.typography.labelSm.breakingAtSpaces(),
        )
    }
}

private val SectionActionIconSize = 18.dp
