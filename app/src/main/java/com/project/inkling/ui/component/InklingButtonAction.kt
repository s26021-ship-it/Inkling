package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier

/** 버튼을 직접 배치하는 컴포넌트(하단 고정 바, 다이얼로그, 빈 상태)에 넘기는 버튼 하나. */
@Immutable
data class InklingButtonAction(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    @param:DrawableRes val icon: Int? = null,
)

@Composable
internal fun PrimaryActionButton(
    action: InklingButtonAction,
    modifier: Modifier = Modifier,
    size: InklingButtonSize = InklingButtonSize.Large,
) {
    InklingPrimaryButton(
        text = action.text,
        onClick = action.onClick,
        modifier = modifier,
        size = size,
        enabled = action.enabled,
        icon = action.icon,
    )
}

@Composable
internal fun SecondaryActionButton(
    action: InklingButtonAction,
    size: InklingButtonSize = InklingButtonSize.Large,
) {
    InklingSecondaryButton(
        text = action.text,
        onClick = action.onClick,
        size = size,
        enabled = action.enabled,
        icon = action.icon,
    )
}
