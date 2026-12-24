package com.project.inkling.ui.quote.save

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** "인식된 문장" 오른쪽의 고치기. 줄 높이를 늘리지 않고 누르는 영역만 48dp로 넓어진다. */
@Composable
internal fun EditQuoteAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val contentColor = InklingTheme.colors.text.accent
    Row(
        modifier = modifier
            .clip(InklingTheme.shapes.xs)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Pen),
            contentDescription = null,
            modifier = Modifier.size(EditIconSize),
            tint = contentColor,
        )
        Text(
            text = stringResource(R.string.quote_save_edit),
            color = contentColor,
            style = InklingTheme.typography.labelSmBold,
        )
    }
}

/** 담은 문장 카드 아래의 "생각 남기기". */
@Composable
internal fun AddThoughtAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(InklingTheme.shapes.xs)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = ThoughtActionMinHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = stringResource(R.string.quote_save_add_thought),
            color = InklingTheme.colors.text.accent,
            style = InklingTheme.typography.labelSmBold.breakingAtSpaces(),
        )
    }
}

/**
 * 담은 문장 카드의 X. 카드 높이에 영향을 주지 않도록 크기를 0으로 알리고 행의 오른쪽 위에 겹친다.
 * `Alignment.TopEnd`로 정렬해 쓴다.
 */
@Composable
internal fun RemoveQuoteAction(number: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.remove_picked_quote, number)
    Box(
        modifier = modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints())
                layout(0, 0) {
                    placeable.placeRelative(
                        x = RemoveEndOverhang.roundToPx() - placeable.width,
                        y = -RemoveTopOverhang.roundToPx(),
                    )
                }
            }
            .size(RemoveTouchSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = RemoveRippleRadius),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Close),
            contentDescription = description,
            modifier = Modifier.size(RemoveIconSize),
            tint = InklingTheme.colors.text.primary,
        )
    }
}

private val EditIconSize = 16.dp
private val ThoughtActionMinHeight = 44.dp
private val RemoveIconSize = 18.dp
private val RemoveRippleRadius = 22.dp
private val RemoveTouchSize = 48.dp

// Figma의 44dp 영역은 행에서 오른쪽 14dp, 위 8dp를 벗어난다. 48dp로 넓힌 2dp씩을 더한다.
private val RemoveEndOverhang = 16.dp
private val RemoveTopOverhang = 10.dp
