package com.project.inkling.ui.component

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

enum class InklingTextAreaStyle {
    /** 책에서 옮긴 문장. 세리프 글꼴 */
    Quote,

    /** 감상과 생각 */
    Review,
}

/** 내용에 따라 높이가 늘어나는 긴 글 입력. 스크롤은 화면이 맡는다. */
@Composable
fun InklingTextArea(
    state: TextFieldState,
    placeholder: String,
    style: InklingTextAreaStyle,
    modifier: Modifier = Modifier,
    inputTransformation: InputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val colors = InklingTheme.colors
    val textStyle = when (style) {
        InklingTextAreaStyle.Quote -> InklingTheme.typography.quoteList
        InklingTextAreaStyle.Review -> InklingTheme.typography.bodyMd
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isFocusedInPreview = LocalPreviewInteraction.current is FocusInteraction.Focus
    val contentInset = FieldContentInset

    BasicTextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .semantics { hintText = placeholder },
        inputTransformation = inputTransformation,
        textStyle = textStyle.copy(color = colors.text.primary),
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = TextFieldLineLimits.MultiLine(),
        interactionSource = interactionSource,
        cursorBrush = SolidColor(colors.text.accent),
        outputTransformation = quoteOutputTransformation(textStyle),
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .fieldContainer(isHighlighted = isFocused || isFocusedInPreview)
                    .heightIn(min = TextAreaMinHeight)
                    .padding(contentInset),
            ) {
                if (state.text.isEmpty()) {
                    FieldPlaceholder(text = placeholder, textStyle = textStyle)
                }
                innerTextField()
            }
        },
    )
}

private val TextAreaMinHeight = 96.dp
