package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 배경 없는 글자 버튼. 보이는 높이는 44dp이고 누르는 영역은 Compose가 48dp로 넓힌다. */
@Composable
fun InklingTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    val contentColor = InklingTheme.colors.text.accent
    Row(
        modifier = modifier
            .clip(InklingTheme.shapes.sm)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = TextButtonHeight),
        horizontalArrangement = Arrangement.spacedBy(
            space = InklingTheme.spacing.space8,
            alignment = Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(TextButtonIconSize),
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

private val TextButtonHeight = 44.dp
private val TextButtonIconSize = 18.dp
