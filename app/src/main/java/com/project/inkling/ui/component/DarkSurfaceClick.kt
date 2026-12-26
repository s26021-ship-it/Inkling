package com.project.inkling.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.project.inkling.ui.theme.InklingTheme

/** 네이비 면을 누르는 버튼. 기본 물결은 잉크색이라 네이비 위에서 보이지 않아 흰 물결을 쓴다. */
@Composable
internal fun Modifier.darkSurfaceClick(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = clickable(
    interactionSource = null,
    indication = ripple(color = InklingTheme.colors.text.inverse),
    enabled = enabled,
    onClickLabel = onClickLabel,
    role = Role.Button,
    onClick = onClick,
)
