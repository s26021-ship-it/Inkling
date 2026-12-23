package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Composable
fun InklingSearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val textStyle = InklingTheme.typography.bodyMd
    val isEmpty = state.text.isEmpty()
    val contentInset = FieldContentInset

    Box(modifier = modifier.fillMaxWidth()) {
        BasicTextField(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { hintText = placeholder },
            textStyle = textStyle.copy(color = colors.text.primary),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.text.accent),
            decorator = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fieldContainer()
                        .heightIn(min = FieldMinHeight)
                        .padding(
                            start = contentInset,
                            top = spacing.space8,
                            end = if (isEmpty) {
                                contentInset
                            } else {
                                contentInset + FieldIconSize + spacing.space12
                            },
                            bottom = spacing.space8,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(spacing.space12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(InklingIcons.Search),
                        contentDescription = null,
                        modifier = Modifier.size(FieldIconSize),
                        tint = if (isEmpty) colors.text.secondary else colors.text.primary,
                    )
                    Box(
                        modifier = Modifier.weight(1f),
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
                }
            },
        )
        if (!isEmpty) {
            ClearTextButton(state = state, modifier = Modifier.align(Alignment.CenterEnd))
        }
    }
}
