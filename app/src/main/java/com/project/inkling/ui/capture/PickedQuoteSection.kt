package com.project.inkling.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.PickedQuoteRow
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingTheme

/** 담은 문장. 두 줄 높이에서 안쪽을 스크롤해 책이 차지하는 높이가 흔들리지 않게 한다. */
@Composable
internal fun PickedQuoteSection(
    quotes: List<PickedQuote>,
    onQuoteClick: (id: Int) -> Unit,
    onQuoteRemoved: (id: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier
            .inklingContentWidth()
            .padding(
                start = spacing.space20,
                top = spacing.space12,
                end = spacing.space20,
                bottom = if (quotes.isEmpty()) spacing.space12 else spacing.space4,
            ),
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) { heading() },
            horizontalArrangement = Arrangement.spacedBy(HeaderGap),
        ) {
            Text(
                text = stringResource(R.string.capture_picked_quotes),
                color = InklingTheme.colors.text.primary,
                style = InklingTheme.typography.labelMd.breakingAtSpaces(),
            )
            Text(
                text = quotes.size.toString(),
                color = InklingTheme.colors.text.accent,
                style = InklingTheme.typography.labelMd,
            )
        }
        if (quotes.isEmpty()) {
            Spacer(Modifier.height(spacing.space4))
            EmptyPickedQuotes()
        } else {
            PickedQuoteList(quotes, onQuoteClick, onQuoteRemoved)
        }
    }
}

@Composable
private fun PickedQuoteList(
    quotes: List<PickedQuote>,
    onQuoteClick: (id: Int) -> Unit,
    onQuoteRemoved: (id: Int) -> Unit,
) {
    val listState = rememberLazyListState()
    var previousCount by remember { mutableIntStateOf(quotes.size) }
    // 새로 담은 문장이 보이도록 끝으로 옮긴다.
    LaunchedEffect(quotes.size) {
        if (quotes.size > previousCount) listState.scrollToItem(quotes.lastIndex)
        previousCount = quotes.size
    }
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(ListHeight * fontScale),
        state = listState,
    ) {
        itemsIndexed(quotes, key = { _, quote -> quote.id }) { index, quote ->
            PickedQuoteRow(
                number = index + 1,
                quote = quote.text,
                onClick = { onQuoteClick(quote.id) },
                onRemoveClick = { onQuoteRemoved(quote.id) },
            )
        }
    }
}

@Composable
private fun EmptyPickedQuotes() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(InklingTheme.colors.surface.tint, InklingTheme.shapes.md)
            .heightIn(min = EmptyBoxHeight)
            .padding(horizontal = InklingTheme.spacing.space12),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val titleStyle = InklingTheme.typography.bodySm
        Text(
            text = stringResource(R.string.capture_empty_title),
            modifier = Modifier.snapToLineHeight(titleStyle),
            color = InklingTheme.colors.text.primary,
            style = titleStyle.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
        val descriptionStyle = InklingTheme.typography.captionMd
        Text(
            text = stringResource(R.string.capture_empty_description),
            modifier = Modifier.snapToLineHeight(descriptionStyle),
            color = InklingTheme.colors.text.secondary,
            style = descriptionStyle.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
    }
}

private val HeaderGap = 6.dp
private val ListHeight = 88.dp
private val EmptyBoxHeight = 76.dp
