package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 시트와 설정의 메뉴 한 줄. 좌우 여백이 없으므로 화면이나 시트의 여백 안에 둔다. */
@Composable
fun InklingMenuRow(
    @DrawableRes icon: Int,
    label: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    value: String? = null,
    showsForwardIcon: Boolean = false,
    isDestructive: Boolean = false,
) {
    val colors = InklingTheme.colors
    val interactionModifier = if (onClick == null) {
        Modifier.semantics(mergeDescendants = true) {}
    } else {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    }
    MenuRowLayout(
        icon = icon,
        label = label,
        contentColor = if (isDestructive) colors.action.danger else colors.text.primary,
        value = value,
        modifier = modifier.then(interactionModifier),
    ) {
        if (showsForwardIcon) {
            Icon(
                painter = painterResource(InklingIcons.Forward),
                contentDescription = null,
                modifier = Modifier.size(MenuForwardIconSize),
                tint = colors.text.secondary,
            )
        }
    }
}

/** 행 전체를 눌러 켜고 끄는 메뉴. [icon]이 없으면 라벨이 행의 왼쪽 끝에서 시작한다. */
@Composable
fun InklingToggleMenuRow(
    @DrawableRes icon: Int?,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    MenuRowLayout(
        icon = icon,
        label = label,
        contentColor = InklingTheme.colors.text.primary,
        value = null,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
    ) {
        InklingToggle(checked = checked, enabled = enabled)
    }
}

@Composable
private fun MenuRowLayout(
    @DrawableRes icon: Int?,
    label: String,
    contentColor: Color,
    value: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    val spacing = InklingTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MenuRowMinHeight)
            .padding(vertical = spacing.space4),
        horizontalArrangement = Arrangement.spacedBy(spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(MenuIconSize),
                tint = contentColor,
            )
        }
        MenuLabelAndValue(
            label = label,
            value = value,
            labelColor = contentColor,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

/** 한 줄에 들어가면 값을 오른쪽 끝에, 아니면 라벨 아래에 둔다. */
@Composable
private fun MenuLabelAndValue(
    label: String,
    value: String?,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing.space12
    Layout(
        contents = listOf(
            {
                Text(
                    text = label,
                    color = labelColor,
                    style = InklingTheme.typography.bodyMd.breakingAtSpaces(),
                )
            },
            {
                if (value != null) {
                    Text(
                        text = value,
                        color = InklingTheme.colors.text.secondary,
                        style = InklingTheme.typography.bodySm.breakingAtSpaces(),
                    )
                }
            },
        ),
        modifier = modifier,
    ) { (labelMeasurables, valueMeasurables), constraints ->
        val labelMeasurable = labelMeasurables.single()
        val valueMeasurable = valueMeasurables.firstOrNull()
        val width = constraints.maxWidth
        val looseConstraints = Constraints(maxWidth = width)
        val labelPlaceable = labelMeasurable.measure(looseConstraints)
        val valuePlaceable = valueMeasurable?.measure(looseConstraints)
        val valueHeight = valuePlaceable?.height ?: 0
        val textWidth = labelMeasurable.maxIntrinsicWidth(Constraints.Infinity) +
            spacing.roundToPx() +
            (valueMeasurable?.maxIntrinsicWidth(Constraints.Infinity) ?: 0)
        val fitsOnOneLine = valueMeasurable == null || textWidth <= width
        val height = if (fitsOnOneLine) {
            maxOf(labelPlaceable.height, valueHeight)
        } else {
            labelPlaceable.height + valueHeight
        }
        layout(width, height) {
            if (fitsOnOneLine) {
                labelPlaceable.placeRelative(0, (height - labelPlaceable.height) / 2)
                valuePlaceable?.placeRelative(
                    x = width - valuePlaceable.width,
                    y = (height - valuePlaceable.height) / 2,
                )
            } else {
                labelPlaceable.placeRelative(0, 0)
                valuePlaceable?.placeRelative(0, labelPlaceable.height)
            }
        }
    }
}

private val MenuRowMinHeight = 52.dp
private val MenuIconSize = 24.dp
private val MenuForwardIconSize = 20.dp
