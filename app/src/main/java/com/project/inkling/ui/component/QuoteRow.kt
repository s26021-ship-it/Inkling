package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 모은 문장 하나를 담은 카드. 출처, 쪽수, 날짜는 없으면 자리도 두지 않는다.
 *
 * @param source "헤르만 헤세, 『데미안』"처럼 화면이 만든 글. 한 줄(큰 글꼴에서는 두 줄)보다 길 때만 줄인다.
 */
@Composable
fun QuoteRow(
    quote: String,
    modifier: Modifier = Modifier,
    source: String? = null,
    page: String? = null,
    date: String? = null,
    thought: String? = null,
    onClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
) {
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.lg
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fieldContainer(shape = shape)
            .optionalClick(shape, onClick)
            .padding(FieldContentInset),
        verticalArrangement = Arrangement.spacedBy(spacing.space12),
    ) {
        Text(
            text = quoteText(quote, InklingTheme.typography.quoteList),
            color = InklingTheme.colors.text.primary,
            style = InklingTheme.typography.quoteList.breakingAtSpaces(),
        )
        if (!thought.isNullOrBlank()) {
            QuoteThought(thought)
        }
        val details = listOfNotNull(source, page, date).filter { it.isNotBlank() }
        if (details.isNotEmpty() || onMoreClick != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuoteDetails(
                    details = details,
                    sourceMaxLines = if (!source.isNullOrBlank() && isLargeFontScale()) {
                        LARGE_FONT_SOURCE_MAX_LINES
                    } else {
                        1
                    },
                    modifier = Modifier.weight(1f),
                )
                if (onMoreClick != null) {
                    InklingIconButton(
                        icon = InklingIcons.More,
                        contentDescription = stringResource(R.string.quote_more),
                        onClick = onMoreClick,
                        modifier = Modifier.reportSize(MoreIconSize),
                        tint = InklingTheme.colors.text.secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuoteThought(thought: String) {
    val spacing = InklingTheme.spacing
    val contentColor = InklingTheme.colors.text.secondary
    val textStyle = InklingTheme.typography.bodySm
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(InklingTheme.colors.surface.tint, InklingTheme.shapes.sm)
            .padding(spacing.space12),
        horizontalArrangement = Arrangement.spacedBy(spacing.space8),
    ) {
        Icon(
            painter = painterResource(InklingIcons.Pen),
            contentDescription = null,
            modifier = Modifier
                .padding(top = ThoughtIconTop)
                .size(ThoughtIconSize),
            tint = contentColor,
        )
        Text(
            text = thought,
            modifier = Modifier.snapToLineHeight(textStyle),
            color = contentColor,
            style = textStyle.breakingAtSpaces(),
        )
    }
}

/** 한 줄에 다 들어가지 않으면 항목 단위로 줄을 바꾼다. 가운뎃점은 같은 줄의 항목 사이에만 둔다. */
@Composable
private fun QuoteDetails(details: List<String>, sourceMaxLines: Int, modifier: Modifier = Modifier) {
    val spacing = InklingTheme.spacing.space4
    Layout(
        contents = listOf(
            {
                details.forEachIndexed { index, detail ->
                    QuoteDetail(detail, maxLines = if (index == 0) sourceMaxLines else 1)
                }
            },
            { repeat(details.size - 1) { DetailSeparator() } },
        ),
        modifier = modifier,
    ) { (detailMeasurables, separatorMeasurables), constraints ->
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val items = detailMeasurables.map { it.measure(childConstraints) }
        val separators = separatorMeasurables.map { it.measure(childConstraints) }
        val gap = spacing.roundToPx()
        val positions = mutableListOf<IntOffset>()
        val separatorPositions = mutableMapOf<Int, IntOffset>()
        var x = 0
        var lineTop = 0
        var lineHeight = 0
        items.forEachIndexed { index, item ->
            if (index > 0) {
                val separatorX = x + gap
                val nextX = separatorX + separators[index - 1].width + gap
                if (nextX + item.width <= constraints.maxWidth) {
                    separatorPositions[index - 1] = IntOffset(separatorX, lineTop)
                    x = nextX
                } else {
                    x = 0
                    lineTop += lineHeight
                    lineHeight = 0
                }
            }
            positions += IntOffset(x, lineTop)
            x += item.width
            lineHeight = maxOf(lineHeight, item.height)
        }
        layout(constraints.maxWidth, lineTop + lineHeight) {
            items.forEachIndexed { index, item -> item.placeRelative(positions[index]) }
            separatorPositions.forEach { (index, position) ->
                separators[index].placeRelative(position)
            }
        }
    }
}

@Composable
private fun QuoteDetail(text: String, maxLines: Int) {
    Text(
        text = text,
        color = InklingTheme.colors.text.secondary,
        style = InklingTheme.typography.captionMd,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun DetailSeparator() {
    Text(
        text = "·",
        modifier = Modifier.clearAndSetSemantics { testTag = DETAIL_SEPARATOR_TAG },
        color = InklingTheme.colors.text.secondary,
        style = InklingTheme.typography.captionMd,
    )
}

private const val LARGE_FONT_SOURCE_MAX_LINES = 2
internal const val DETAIL_SEPARATOR_TAG = "quoteDetailSeparator"
private val MoreIconSize = 24.dp
private val ThoughtIconSize = 16.dp
private val ThoughtIconTop = 2.dp
