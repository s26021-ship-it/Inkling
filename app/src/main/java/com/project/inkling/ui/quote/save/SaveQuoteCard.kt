package com.project.inkling.ui.quote.save

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.FieldBorderWidth
import com.project.inkling.ui.component.FieldPlaceholder
import com.project.inkling.ui.component.NumberBadge
import com.project.inkling.ui.component.ThoughtMemo
import com.project.inkling.ui.component.fieldContainer
import com.project.inkling.ui.component.quoteOutputTransformation
import com.project.inkling.ui.component.quoteText
import com.project.inkling.ui.theme.InklingTheme

/** 여러 문장을 저장할 때의 문장 한 장. 문장을 누르면 그 자리에서 고친다. */
@Composable
internal fun SaveQuoteCard(
    number: Int,
    quote: QuoteDraftUiState,
    onEditClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onAddThoughtClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    // "생각 남기기"를 눌러 연 칸에만 커서를 둔다. 카드를 다시 만들 때는 가져오지 않는다.
    var isThoughtRequested by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fieldContainer(shape = InklingTheme.shapes.lg)
            // 여백은 테두리 1dp 안쪽에서 센다.
            .padding(FieldBorderWidth)
            .padding(
                start = spacing.space16,
                top = spacing.space16,
                end = spacing.space16,
                bottom = spacing.space4,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.space4),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = spacing.space20),
                horizontalArrangement = Arrangement.spacedBy(BadgeSpacing),
            ) {
                NumberBadge(number, Modifier.padding(top = spacing.space4))
                CardQuote(quote = quote, onEditClick = onEditClick, modifier = Modifier.weight(1f))
            }
            RemoveQuoteAction(
                number = number,
                onClick = onRemoveClick,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
        if (quote.showsThought) {
            CardThought(
                quote = quote,
                requestsFocus = isThoughtRequested,
                onFocusRequested = { isThoughtRequested = false },
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(BadgeSpacing)) {
                // 글꼴 배율에 따라 커지는 번호 원의 폭만 차지해 문장 시작에 맞춘다.
                NumberBadge(number, Modifier.widthOnly())
                AddThoughtAction(
                    onClick = {
                        isThoughtRequested = true
                        onAddThoughtClick()
                    },
                )
            }
        }
    }
}

@Composable
private fun CardQuote(
    quote: QuoteDraftUiState,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val textStyle = InklingTheme.typography.quoteList.copy(color = colors.text.primary)
    val placeholder = stringResource(R.string.quote_save_quote_placeholder)
    val focusRequester = remember { FocusRequester() }
    var wasEditing by remember { mutableStateOf(quote.isEditing) }
    // 눌러서 고치기로 바뀔 때만 커서를 둔다. 화면을 다시 만들 때는 키보드를 띄우지 않는다.
    LaunchedEffect(quote.isEditing) {
        if (quote.isEditing && !wasEditing) focusRequester.requestFocus()
        wasEditing = quote.isEditing
    }

    if (quote.isEditing) {
        BasicTextField(
            state = quote.textState,
            modifier = modifier
                .focusRequester(focusRequester)
                .semantics { hintText = placeholder },
            textStyle = textStyle,
            lineLimits = TextFieldLineLimits.MultiLine(),
            cursorBrush = SolidColor(colors.text.accent),
            outputTransformation = quoteOutputTransformation(textStyle),
            decorator = { innerTextField ->
                Box {
                    if (quote.textState.text.isEmpty()) {
                        FieldPlaceholder(text = placeholder, textStyle = textStyle)
                    }
                    innerTextField()
                }
            },
        )
    } else {
        // 고치다가 다 지운 문장도 다시 누를 수 있게 안내 글을 보인다.
        val text = quote.textState.text.toString()
        Text(
            text = quoteText(text.ifBlank { placeholder }, textStyle),
            modifier = modifier.clickable(
                onClickLabel = stringResource(R.string.quote_edit_action),
                role = Role.Button,
                onClick = onEditClick,
            ),
            style = if (text.isBlank()) textStyle.copy(color = colors.text.secondary) else textStyle,
        )
    }
}

@Composable
private fun CardThought(
    quote: QuoteDraftUiState,
    requestsFocus: Boolean,
    onFocusRequested: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(requestsFocus) {
        if (requestsFocus) {
            focusRequester.requestFocus()
            onFocusRequested()
        }
    }
    ThoughtMemo(
        state = quote.thoughtState,
        modifier = Modifier
            .padding(bottom = InklingTheme.spacing.space12)
            .focusRequester(focusRequester),
    )
}

// 그리지 않고 읽어 주지도 않는 자리. 높이 0, 폭만 남긴다.
private fun Modifier.widthOnly(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, 0) {}
}

private val BadgeSpacing = 10.dp
