package com.project.inkling.ui.capture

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.IconButtonSize
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 찍을 때 플래시를 켤지 고른다. 공통 아이콘 버튼에는 끈 상태와 켬·끔이 없어 따로 둔다. */
@Composable
internal fun FlashButton(
    isOn: Boolean,
    isEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val tint = when {
        !isEnabled -> colors.text.disabled
        isOn -> colors.card.tan.background
        else -> colors.text.inverse
    }
    val state = stringResource(if (isOn) R.string.capture_flash_on else R.string.capture_flash_off)
    Box(
        modifier = modifier
            .size(IconButtonSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = IconButtonSize / 2, color = tint),
                enabled = isEnabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { stateDescription = state },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Flash),
            contentDescription = stringResource(R.string.capture_flash),
            modifier = Modifier.size(FlashIconSize),
            tint = tint,
        )
    }
}

private val FlashIconSize = 24.dp
