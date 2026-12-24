package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

enum class InklingButtonSize { Large, Medium, Small }

/** 화면에서 가장 중요한 동작. 큰 크기는 한 화면에 하나만 쓴다. */
@Composable
fun InklingPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: InklingButtonSize = InklingButtonSize.Large,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    val colors = InklingTheme.colors
    InklingButtonLayout(
        text = text,
        onClick = onClick,
        metrics = buttonMetrics(size),
        restingColors = if (enabled) {
            InklingButtonColors(container = colors.action.primary, content = colors.text.inverse)
        } else {
            InklingButtonColors(container = colors.action.disabled, content = colors.text.secondary)
        },
        pressedContainer = colors.action.pressed,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
    )
}

@Composable
fun InklingSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: InklingButtonSize = InklingButtonSize.Large,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    val colors = InklingTheme.colors
    InklingButtonLayout(
        text = text,
        onClick = onClick,
        metrics = buttonMetrics(size),
        restingColors = InklingButtonColors(
            container = colors.surface.card,
            content = if (enabled) colors.text.brand else colors.text.secondary,
            border = if (enabled) colors.border.control else colors.border.default,
        ),
        pressedContainer = colors.surface.tint,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
    )
}

/** 네이비 배경 위에 쓰는 버튼. Figma에 큰 크기만 있어 크기를 고를 수 없다. */
@Composable
fun InklingWhiteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    val colors = InklingTheme.colors
    InklingButtonLayout(
        text = text,
        onClick = onClick,
        metrics = buttonMetrics(InklingButtonSize.Large),
        restingColors = InklingButtonColors(
            container = colors.surface.card,
            content = colors.text.brand,
        ),
        pressedContainer = colors.surface.tint,
        modifier = modifier,
        icon = icon,
    )
}

/** 되돌릴 수 없는 동작을 확인하는 다이얼로그 버튼. Figma에 중간 크기만 있어 크기를 고를 수 없다. */
@Composable
fun InklingDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    val colors = InklingTheme.colors
    InklingButtonLayout(
        text = text,
        onClick = onClick,
        metrics = buttonMetrics(InklingButtonSize.Medium),
        restingColors = if (enabled) {
            InklingButtonColors(container = colors.action.danger, content = colors.text.inverse)
        } else {
            InklingButtonColors(container = colors.action.disabled, content = colors.text.secondary)
        },
        // Figma에 삭제 버튼의 눌림 색이 없어 다른 버튼의 눌림 색을 얹어 어둡게 한다.
        pressedContainer = colors.action.pressed
            .copy(alpha = DANGER_PRESSED_OVERLAY_ALPHA)
            .compositeOver(colors.action.danger),
        modifier = modifier,
        enabled = enabled,
        icon = icon,
    )
}

/** 목록의 행 끝에 두는 옅은 색 버튼. Figma에 작은 크기만 있어 크기를 고를 수 없다. */
@Composable
fun InklingTintButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = InklingTheme.colors
    InklingButtonLayout(
        text = text,
        onClick = onClick,
        metrics = buttonMetrics(InklingButtonSize.Small),
        restingColors = InklingButtonColors(
            container = colors.surface.tint,
            content = if (enabled) colors.text.brand else colors.text.secondary,
        ),
        pressedContainer = colors.surface.selected,
        modifier = modifier,
        enabled = enabled,
    )
}

@Composable
private fun InklingButtonLayout(
    text: String,
    onClick: () -> Unit,
    metrics: InklingButtonMetrics,
    restingColors: InklingButtonColors,
    pressedContainer: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressedInPreview = LocalPreviewInteraction.current is PressInteraction.Press
    val containerColor = if (enabled && (isPressed || isFocused || isPressedInPreview)) {
        pressedContainer
    } else {
        restingColors.container
    }
    // Figma의 보조 버튼은 테두리가 여백 바깥에 더해져 폭만 2dp 넓다.
    val borderWidth = if (restingColors.border == null) 0.dp else ButtonBorderWidth

    Row(
        modifier = modifier
            .heightIn(min = metrics.minHeight)
            .background(containerColor, metrics.shape)
            .then(
                if (restingColors.border == null) {
                    Modifier
                } else {
                    Modifier.border(BorderStroke(borderWidth, restingColors.border), metrics.shape)
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(
                horizontal = metrics.horizontalPadding + borderWidth,
                vertical = metrics.verticalPadding,
            ),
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
                modifier = Modifier.size(ButtonIconSize),
                tint = restingColors.content,
            )
        }
        Text(
            text = text,
            color = restingColors.content,
            style = metrics.textStyle.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
    }
}

@Immutable
private data class InklingButtonColors(
    val container: Color,
    val content: Color,
    val border: Color? = null,
)

@Immutable
private data class InklingButtonMetrics(
    val minHeight: Dp,
    val horizontalPadding: Dp,
    // 한 줄일 때는 minHeight가 높이를 정하고, 글자가 커지거나 줄이 바뀌면 이 여백이 남는다.
    val verticalPadding: Dp,
    val shape: Shape,
    val textStyle: TextStyle,
)

@Composable
private fun buttonMetrics(size: InklingButtonSize): InklingButtonMetrics {
    val spacing = InklingTheme.spacing
    val shapes = InklingTheme.shapes
    val typography = InklingTheme.typography
    return when (size) {
        InklingButtonSize.Large -> InklingButtonMetrics(
            minHeight = LargeButtonHeight,
            horizontalPadding = spacing.space24,
            verticalPadding = spacing.space12,
            shape = shapes.md,
            textStyle = typography.labelLg,
        )

        InklingButtonSize.Medium -> InklingButtonMetrics(
            minHeight = MediumButtonHeight,
            horizontalPadding = spacing.space20,
            verticalPadding = spacing.space8,
            shape = shapes.md,
            textStyle = typography.labelMd,
        )

        InklingButtonSize.Small -> InklingButtonMetrics(
            minHeight = SmallButtonHeight,
            horizontalPadding = spacing.space16,
            verticalPadding = spacing.space4,
            shape = shapes.sm,
            textStyle = typography.labelSmBold,
        )
    }
}

private const val DANGER_PRESSED_OVERLAY_ALPHA = 0.16f
private val LargeButtonHeight = 56.dp
private val MediumButtonHeight = 48.dp
private val SmallButtonHeight = 36.dp
private val ButtonBorderWidth = 1.dp
private val ButtonIconSize = 20.dp
