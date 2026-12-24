package com.project.inkling.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 누르면 날짜를 고르는 칸. [date]는 화면이 정한 형식(2026.11.02)의 글자다.
 *
 * 날짜가 달력 아이콘 옆에 한 줄로 들어가지 않으면 아이콘을 라벨 줄로 올려 날짜가 폭을 다 쓰게 한다.
 */
@Composable
fun InklingDateField(
    label: String,
    date: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DateFieldCell(
        label = label,
        date = date,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.md)
            .fieldContainer(),
        horizontalPadding = FieldContentInset,
    )
}

/** 테두리 없이 라벨, 날짜, 달력 아이콘만 그린다. 바깥 모양은 담는 쪽이 정한다. */
@Composable
internal fun DateFieldCell(
    label: String,
    date: String,
    onClick: () -> Unit,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    val spacing = InklingTheme.spacing
    Layout(
        content = {
            Text(
                text = label,
                color = colors.text.secondary,
                style = typography.captionMd.breakingAtSpaces(),
            )
            Text(
                // 그래도 넘치면 숫자 중간이 아니라 점 뒤에서 줄을 바꾼다.
                text = date.replace(".", ".$ZERO_WIDTH_SPACE"),
                modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(date) },
                color = colors.text.primary,
                style = typography.labelMd,
            )
            Icon(
                painter = painterResource(InklingIcons.Calendar),
                contentDescription = null,
                modifier = Modifier.size(FieldIconSize),
                tint = colors.text.secondary,
            )
        },
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = DateFieldMinHeight)
            .padding(horizontal = horizontalPadding, vertical = spacing.space8),
    ) { (labelMeasurable, dateMeasurable, iconMeasurable), constraints ->
        val width = constraints.maxWidth
        val iconPlaceable = iconMeasurable.measure(Constraints())
        val besideIconWidth = (width - spacing.space8.roundToPx() - iconPlaceable.width)
            .coerceAtLeast(0)
        val isDateBesideIcon =
            dateMeasurable.maxIntrinsicWidth(Constraints.Infinity) <= besideIconWidth
        val labelPlaceable = labelMeasurable.measure(Constraints(maxWidth = besideIconWidth))
        val datePlaceable = dateMeasurable.measure(
            Constraints(maxWidth = if (isDateBesideIcon) besideIconWidth else width),
        )
        val textHeight = labelPlaceable.height + datePlaceable.height
        val height = maxOf(constraints.minHeight, textHeight)
        val textTop = (height - textHeight) / 2
        layout(width, height) {
            labelPlaceable.placeRelative(0, textTop)
            datePlaceable.placeRelative(0, textTop + labelPlaceable.height)
            iconPlaceable.placeRelative(
                x = width - iconPlaceable.width,
                y = if (isDateBesideIcon) (height - iconPlaceable.height) / 2 else textTop,
            )
        }
    }
}

internal const val ZERO_WIDTH_SPACE = "\u200B"
private val DateFieldMinHeight = 64.dp
