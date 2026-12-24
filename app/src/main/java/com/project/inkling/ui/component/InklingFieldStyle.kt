package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 테두리는 배치에 영향을 주지 않아, 입력 중이나 오류로 두꺼워져도 글자가 움직이지 않는다. */
@Composable
internal fun Modifier.fieldContainer(
    isHighlighted: Boolean = false,
    shape: Shape = InklingTheme.shapes.md,
): Modifier {
    val colors = InklingTheme.colors
    return this
        .background(colors.surface.card, shape)
        .border(
            width = if (isHighlighted) HighlightedFieldBorderWidth else FieldBorderWidth,
            color = if (isHighlighted) colors.border.strong else colors.border.default,
            shape = shape,
        )
}

/** Figma는 여백 16dp 바깥에 테두리 1dp가 더해져 내용이 17dp에서 시작한다. */
internal val FieldContentInset
    @Composable get() = InklingTheme.spacing.space16 + FieldBorderWidth

/** 안내 글은 입력 칸의 hintText로 읽히므로 접근성 트리에서는 뺀다. */
@Composable
internal fun FieldPlaceholder(
    text: String,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        modifier = modifier.clearAndSetSemantics {},
        color = InklingTheme.colors.text.secondary,
        style = textStyle,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 아이콘의 보이는 오른쪽 여백을 누르는 영역(48dp)에 포함한다. 칸의 오른쪽 끝에 붙여 쓴다. */
@Composable
internal fun ClearTextButton(state: TextFieldState, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(IconButtonSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = ClearRippleRadius),
                role = Role.Button,
                onClick = state::clearText,
            )
            .padding(end = FieldContentInset),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Close),
            contentDescription = stringResource(R.string.clear_text),
            modifier = Modifier.size(FieldIconSize),
            tint = InklingTheme.colors.text.secondary,
        )
    }
}

internal const val SINGLE_LINE_PLACEHOLDER_MAX_LINES = 2
internal val FieldMinHeight = 48.dp
internal val FieldIconSize = 20.dp
private val ClearRippleRadius = 20.dp
internal val FieldBorderWidth = 1.dp
private val HighlightedFieldBorderWidth = 1.5.dp
