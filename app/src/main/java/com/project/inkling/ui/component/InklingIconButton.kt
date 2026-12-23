package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 아이콘만 있는 버튼. Figma의 44dp 영역 대신 48dp를 차지하므로 바깥 여백을 2dp씩 줄여 배치한다. */
@Composable
fun InklingIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = InklingTheme.colors.text.primary,
) {
    Box(
        modifier = modifier
            .size(IconButtonSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = IconButtonSize / 2, color = tint),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(IconButtonIconSize),
            tint = tint,
        )
    }
}

internal val IconButtonSize = 48.dp
private val IconButtonIconSize = 24.dp
