package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme

/** 책 띠 오른쪽의 쪽수 입력 칸. 숫자만 다섯 자리까지 받는다. */
@Composable
fun PageField(state: TextFieldState, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    val hint = stringResource(R.string.page_field_hint)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHighlighted = isFocused || LocalPreviewInteraction.current is FocusInteraction.Focus
    val textMeasurer = rememberTextMeasurer()
    val numberWidth = with(LocalDensity.current) {
        textMeasurer.measure(state.text.toString(), typography.labelMd).size.width.toDp()
    }
    BasicTextField(
        state = state,
        modifier = modifier
            .widthIn(min = PageFieldMinWidth)
            .semantics { hintText = hint },
        inputTransformation = PageInputTransformation,
        textStyle = typography.labelMd.copy(color = colors.text.primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(colors.text.accent),
        decorator = { innerTextField ->
            Row(
                modifier = Modifier
                    .then(
                        if (isHighlighted) {
                            Modifier.fieldContainer(isHighlighted = true)
                        } else {
                            Modifier.background(colors.surface.tint, InklingTheme.shapes.md)
                        },
                    )
                    .heightIn(min = FieldMinHeight)
                    .padding(horizontal = InklingTheme.spacing.space8),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 한 줄 입력은 열 글자 폭을 기본으로 차지하므로 숫자의 폭으로 좁힌다.
                Box(Modifier.width(numberWidth + CursorWidth)) { innerTextField() }
                // 비어 있으면 무엇을 적는 칸인지 단위 대신 이름으로 알린다.
                Text(
                    text = if (state.text.isEmpty() && !isHighlighted) {
                        hint
                    } else {
                        stringResource(R.string.page_unit)
                    },
                    modifier = Modifier.clearAndSetSemantics {},
                    color = colors.text.secondary,
                    style = typography.bodySm,
                    maxLines = 1,
                )
            }
        },
    )
}

private object PageInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!isPageInput(asCharSequence())) revertAllChanges()
    }
}

internal fun isPageInput(text: CharSequence): Boolean =
    text.length <= PAGE_MAX_DIGITS && text.all { it in '0'..'9' }

private const val PAGE_MAX_DIGITS = 5
private val PageFieldMinWidth = 72.dp

// 숫자와 단위 사이의 2dp에 커서가 들어간다.
private val CursorWidth = 2.dp
