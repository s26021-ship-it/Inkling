package com.project.inkling.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme

/**
 * 문장 아래에 책 띠를 붙인 카드. [bookBand]에는 [BookBand]를 넣는다. 둘 사이에 구분선을 긋는다.
 *
 * 읽기에서는 문장을 누르면 [onEditRequest]를 부르고, [isEditing]이 true가 되면 같은 자리에서 고친다.
 * 문장이 길면 카드가 그만큼 길어진다. 스크롤은 화면이 맡는다.
 */
@Composable
fun QuoteWithBookCard(
    quoteState: TextFieldState,
    isEditing: Boolean,
    onEditRequest: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    bookBand: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isFocusedInPreview = LocalPreviewInteraction.current is FocusInteraction.Focus
    val focusRequester = remember { FocusRequester() }
    var wasEditing by remember { mutableStateOf(isEditing) }
    // 처음부터 고치기인 화면은 키보드를 띄울지 스스로 정한다. 읽다가 고치기로 바뀔 때만 커서를 둔다.
    LaunchedEffect(isEditing) {
        if (isEditing && !wasEditing) focusRequester.requestFocus()
        wasEditing = isEditing
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .fieldContainer(
                isHighlighted = isEditing && (isFocused || isFocusedInPreview),
                shape = InklingTheme.shapes.lg,
            )
            .padding(FieldBorderWidth)
            .clip(CardContentShape),
    ) {
        if (isEditing) {
            EditableQuote(
                state = quoteState,
                placeholder = placeholder,
                keyboardOptions = keyboardOptions,
                interactionSource = interactionSource,
                modifier = Modifier.focusRequester(focusRequester),
            )
        } else {
            UnderlinedQuote(
                text = quoteState.text.toString(),
                style = UnderlinedQuoteStyle.Card,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClickLabel = stringResource(R.string.quote_edit_action),
                        role = Role.Button,
                        onClick = onEditRequest,
                    )
                    .quotePadding(),
                breaksAtSpaces = false,
            )
        }
        Box(Modifier.topDivider(InklingTheme.colors.border.default)) { bookBand() }
    }
}

@Composable
private fun EditableQuote(
    state: TextFieldState,
    placeholder: String,
    keyboardOptions: KeyboardOptions,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
) {
    val appearance = underlinedQuoteAppearance(UnderlinedQuoteStyle.Card)
    BasicTextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .semantics { hintText = placeholder },
        textStyle = appearance.textStyle.copy(color = appearance.textColor),
        keyboardOptions = keyboardOptions,
        lineLimits = TextFieldLineLimits.MultiLine(),
        interactionSource = interactionSource,
        cursorBrush = SolidColor(InklingTheme.colors.text.accent),
        outputTransformation = quoteOutputTransformation(appearance.textStyle),
        decorator = { innerTextField ->
            Box(
                Modifier
                    .quotePadding()
                    .trimFirstLineTop(appearance),
            ) {
                if (state.text.isEmpty()) {
                    FieldPlaceholder(text = placeholder, textStyle = appearance.textStyle)
                }
                innerTextField()
            }
        },
    )
}

// 카드와 띠의 높이가 바뀌지 않게 자리를 차지하지 않고 띠 위에 겹쳐 긋는다.
private fun Modifier.topDivider(color: Color): Modifier = drawWithContent {
    drawContent()
    if (size.height > 0f) drawRect(color, size = size.copy(height = FieldBorderWidth.toPx()))
}

@Composable
private fun Modifier.quotePadding(): Modifier = with(InklingTheme.spacing) {
    padding(start = space20, top = space16, end = space20, bottom = space12)
}

// shapes.lg에서 테두리 1dp를 뺀 안쪽 모서리
private val CardContentShape = RoundedCornerShape(15.dp)
