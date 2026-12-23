package com.project.inkling.ui.component

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 라벨이 있는 한 줄 입력 칸. [errorMessage]가 있으면 테두리를 진하게 하고 아래에 이유를 보여 준다. */
@Composable
fun InklingTextField(
    state: TextFieldState,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    isOptional: Boolean = false,
    errorMessage: String? = null,
    showsClearButton: Boolean = false,
    inputTransformation: InputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val textStyle = InklingTheme.typography.bodyMd
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isFocusedInPreview = LocalPreviewInteraction.current is FocusInteraction.Focus
    val isEmpty = state.text.isEmpty()
    val hasClearButton = showsClearButton && !isEmpty
    val contentInset = FieldContentInset
    val optionalMark = stringResource(R.string.field_optional)
    // 라벨과 안내 글을 입력 칸 한 곳에서 이어서 읽는다. 값이 있어도 어떤 칸인지 알 수 있다.
    val fieldHint = listOfNotNull(
        label,
        optionalMark.takeIf { isOptional },
        placeholder,
    ).joinToString()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.space8),
    ) {
        // 라벨은 아래 입력 칸의 hintText로 함께 읽힌다.
        Box(Modifier.clearAndSetSemantics {}) {
            InklingFieldLabel(text = label, isOptional = isOptional)
        }
        Box {
            BasicTextField(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        hintText = fieldHint
                        errorMessage?.let { error(it) }
                    },
                inputTransformation = inputTransformation,
                textStyle = textStyle.copy(color = colors.text.primary),
                keyboardOptions = keyboardOptions,
                onKeyboardAction = onKeyboardAction,
                lineLimits = TextFieldLineLimits.SingleLine,
                interactionSource = interactionSource,
                cursorBrush = SolidColor(colors.text.accent),
                decorator = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fieldContainer(
                                isHighlighted = isFocused || isFocusedInPreview ||
                                    errorMessage != null,
                            )
                            .heightIn(min = FieldMinHeight)
                            .padding(
                                start = contentInset,
                                top = spacing.space8,
                                end = if (hasClearButton) {
                                    contentInset + FieldIconSize + spacing.space4
                                } else {
                                    contentInset
                                },
                                bottom = spacing.space8,
                            ),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (isEmpty) {
                            FieldPlaceholder(
                                text = placeholder,
                                textStyle = textStyle,
                                maxLines = SINGLE_LINE_PLACEHOLDER_MAX_LINES,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (hasClearButton) {
                ClearTextButton(state = state, modifier = Modifier.align(Alignment.CenterEnd))
            }
        }
        if (errorMessage != null) {
            FieldError(errorMessage)
        }
    }
}

@Composable
private fun FieldError(message: String) {
    val contentColor = InklingTheme.colors.text.primary
    val textStyle = InklingTheme.typography.captionMd
    val firstLineHeight = with(LocalDensity.current) { textStyle.lineHeight.toDp() }
    Row(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
    ) {
        // 글이 여러 줄이 되어도 아이콘은 첫 줄 가운데에 둔다.
        Box(
            modifier = Modifier.height(firstLineHeight),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(InklingIcons.Info),
                contentDescription = null,
                modifier = Modifier.size(ErrorIconSize),
                tint = contentColor,
            )
        }
        Text(text = message, color = contentColor, style = textStyle.breakingAtSpaces())
    }
}

private val ErrorIconSize = 16.dp
