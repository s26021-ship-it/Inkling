package com.project.inkling.ui.component

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 줄 노트에 적는 나의 생각. 줄이 늘면 노트 선과 높이도 늘어난다. 스크롤은 화면이 맡는다. */
@Composable
fun ThoughtMemo(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.thought_placeholder),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val textStyle = InklingTheme.typography.bodyMd.copy(lineHeight = NoteLineHeight)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isFocusedInPreview = LocalPreviewInteraction.current is FocusInteraction.Focus
    val noteLineHeight = with(LocalDensity.current) { textLineHeightPx(textStyle).toDp() }

    val scrollState = rememberScrollState()

    BasicTextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .semantics { hintText = placeholder },
        textStyle = textStyle.copy(color = colors.text.primary),
        keyboardOptions = keyboardOptions,
        lineLimits = TextFieldLineLimits.MultiLine(),
        interactionSource = interactionSource,
        cursorBrush = SolidColor(colors.text.accent),
        scrollState = scrollState,
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .fieldContainer(
                        isHighlighted = isFocused || isFocusedInPreview,
                        shape = InklingTheme.shapes.lg,
                    )
                    .noteLines(
                        color = colors.border.default,
                        horizontalInset = spacing.space16,
                        lineHeight = noteLineHeight,
                        scrollOffset = { scrollState.value },
                    )
                    .heightIn(min = NoteTop + noteLineHeight * NOTE_MIN_LINES + NoteBottom)
                    .padding(
                        start = FieldContentInset,
                        top = NoteTop,
                        end = FieldContentInset,
                        bottom = NoteBottom,
                    ),
            ) {
                if (state.text.isEmpty()) {
                    NotePlaceholder(
                        text = placeholder,
                        textStyle = textStyle,
                        lineHeight = noteLineHeight,
                        showsPen = !isFocused && !isFocusedInPreview,
                    )
                }
                innerTextField()
            }
        },
    )
}

/** 입력을 시작하면 펜을 감추고 글을 커서 자리로 옮긴다. */
@Composable
private fun NotePlaceholder(
    text: String,
    textStyle: TextStyle,
    lineHeight: Dp,
    showsPen: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        if (showsPen) {
            Box(
                modifier = Modifier.size(width = NotePenSize, height = lineHeight),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(InklingIcons.Pen),
                    contentDescription = null,
                    modifier = Modifier.size(NotePenSize),
                    tint = InklingTheme.colors.text.secondary,
                )
            }
        }
        FieldPlaceholder(text = text, textStyle = textStyle)
    }
}

/**
 * 마지막 줄 아래에는 카드 테두리가 있으므로 줄과 줄 사이에만 긋는다.
 *
 * 높이가 모자라면 글이 칸 안에서 밀리므로 [scrollOffset]만큼 선도 같이 민다.
 */
private fun Modifier.noteLines(
    color: Color,
    horizontalInset: Dp,
    lineHeight: Dp,
    scrollOffset: () -> Int,
): Modifier = drawBehind {
    val linePitch = lineHeight.toPx()
    val inset = horizontalInset.toPx()
    val textTop = NoteTop.toPx()
    val textBottom = size.height - NoteBottom.toPx()
    var lineBottom = textTop + linePitch - scrollOffset() % linePitch
    while (lineBottom < textBottom - NoteRuleWidth.toPx()) {
        drawRect(
            color = color,
            topLeft = Offset(inset, lineBottom + NoteRuleGap.toPx()),
            size = Size(size.width - inset * 2, NoteRuleWidth.toPx()),
        )
        lineBottom += linePitch
    }
}

private const val NOTE_MIN_LINES = 3
private val NoteLineHeight = 32.sp

// 테두리 1dp와 안쪽 여백 10dp
private val NoteTop = 11.dp

// 세 줄일 때 카드 높이가 112dp가 되는 나머지
private val NoteBottom = 5.dp
private val NoteRuleGap = 1.dp
private val NoteRuleWidth = 1.dp
private val NotePenSize = 16.dp
