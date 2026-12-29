package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 이미지로 공유하는 4:5 문장 카드. 폭을 정하지 않으면 280dp이고, 폭을 넓히면 글자까지 같은 비율로 커진다.
 *
 * @param source "헤르만 헤세, 『데미안』 98쪽"처럼 화면이 만든 출처. 쪽수를 빼려면 빼고 넘긴다.
 * @param thought 나의 생각을 함께 넣을 때만 넘긴다.
 */
@Composable
fun ShareCard(
    quote: String,
    source: String,
    background: Color,
    modifier: Modifier = Modifier,
    thought: String? = null,
) {
    val colors = InklingTheme.colors
    val shape = InklingTheme.shapes.md
    val density = LocalDensity.current
    val isWhiteCard = background == colors.card.white.background
    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = ShareCardWidth)
            .aspectRatio(SHARE_CARD_RATIO)
            .semantics(mergeDescendants = true) {},
        propagateMinConstraints = true,
    ) {
        // 카드는 그대로 이미지가 되므로 기기의 글꼴 배율을 따르지 않고 카드 폭에만 맞춘다.
        val cardDensity = Density(
            density = with(density) { constraints.maxWidth / ShareCardWidth.toPx() } *
                density.density,
            fontScale = 1f,
        )
        CompositionLocalProvider(LocalDensity provides cardDensity) {
            ShareCardFrame(
                contentColors = shareCardColorsOn(background, colors),
                quote = quote,
                source = source,
                thought = thought?.takeIf { it.isNotBlank() },
                modifier = Modifier
                    .background(background, shape)
                    .then(
                        if (isWhiteCard) {
                            Modifier
                                .border(CardLineWidth, colors.border.default, shape)
                                .padding(CardLineWidth)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

@Composable
private fun ShareCardFrame(
    contentColors: ShareCardColors,
    quote: String,
    source: String,
    thought: String?,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    Column(
        modifier = modifier
            .padding(spacing.space12)
            .border(
                width = CardLineWidth,
                color = contentColors.accent.copy(alpha = FRAME_LINE_ALPHA),
                shape = InklingTheme.shapes.sm,
            )
            .padding(horizontal = spacing.space16, vertical = spacing.space20),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier.clearAndSetSemantics {},
            color = contentColors.content,
            style = typography.logoSm,
        )
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = spacing.space8),
            contentAlignment = Alignment.Center,
        ) {
            ShareCardQuote(
                quote = quote,
                thought = thought,
                contentColors = contentColors,
                availableSize = constraints,
            )
        }
        ShareCardSource(source = source, contentColors = contentColors)
    }
}

/**
 * 문장이 자리에 다 들어가는 가장 큰 글자를 고른다.
 *
 * 가장 작은 글자로도 넘치면 생각을 한 줄까지 줄여 자리를 내주고, 그래도 넘칠 때만 문장을 말줄임한다.
 */
@Composable
private fun ShareCardQuote(
    quote: String,
    thought: String?,
    contentColors: ShareCardColors,
    availableSize: Constraints,
) {
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val thoughtStyle = typography.captionMd.breakingAtSpaces().copy(textAlign = TextAlign.Center)
    val quoteStyles = remember(typography) {
        listOf(
            typography.quoteDetail,
            typography.quoteHeroLong,
            typography.quoteList,
            typography.quoteSmall.copy(lineHeight = typography.bodyMd.lineHeight),
        ).map { it.breakingAtSpaces().copy(textAlign = TextAlign.Center) }
    }
    // 부호 크기는 글자 크기에 대한 비율이라 모든 크기에 같은 글을 쓴다.
    val styledQuote = remember(quote, quoteStyles) { quoteText(quote, quoteStyles.first()) }
    val fit = remember(styledQuote, thought, availableSize, density, textMeasurer, quoteStyles) {
        val textWidth = Constraints(maxWidth = availableSize.maxWidth)
        val gap = with(density) { spacing.space8.roundToPx() }
        val quoteMarks = with(density) { (QuoteMarkSize * 2).roundToPx() } + gap * 2
        val thoughtLineOptions = if (thought == null) listOf(0) else THOUGHT_MAX_LINES downTo 1
        val candidates = thoughtLineOptions.map { thoughtMaxLines ->
            val thoughtHeight = if (thought == null) {
                0
            } else {
                gap + textMeasurer.measure(
                    text = thought,
                    style = thoughtStyle,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = thoughtMaxLines,
                    constraints = textWidth,
                ).size.height
            }
            thoughtMaxLines to availableSize.maxHeight - quoteMarks - thoughtHeight
        }
        candidates.firstNotNullOfOrNull { (thoughtMaxLines, quoteHeight) ->
            quoteStyles
                .firstOrNull { style ->
                    textMeasurer.measure(styledQuote, style, constraints = textWidth)
                        .size.height <= quoteHeight
                }
                ?.let { style -> QuoteFit(style, quoteMaxLines = Int.MAX_VALUE, thoughtMaxLines) }
        } ?: run {
            val (thoughtMaxLines, quoteHeight) = candidates.last()
            val style = quoteStyles.last()
            val lineHeight = with(density) { textLineHeightPx(style) }
            QuoteFit(
                style = style,
                quoteMaxLines = (quoteHeight / lineHeight).toInt().coerceAtLeast(1),
                thoughtMaxLines = thoughtMaxLines,
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        QuoteMark(contentColors.accent, Modifier.align(Alignment.Start))
        Text(
            text = styledQuote,
            color = contentColors.content,
            style = fit.style,
            maxLines = fit.quoteMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
        QuoteMark(
            tint = contentColors.accent,
            modifier = Modifier
                .align(Alignment.End)
                .rotate(CLOSING_MARK_DEGREES),
        )
        if (thought != null) {
            Text(
                text = thought,
                color = contentColors.source,
                style = thoughtStyle,
                maxLines = fit.thoughtMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuoteMark(tint: Color, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(InklingIcons.Quote),
        contentDescription = null,
        modifier = modifier.size(QuoteMarkSize),
        tint = tint,
    )
}

@Composable
private fun ShareCardSource(source: String, contentColors: ShareCardColors) {
    Column(
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(
            Modifier
                .size(width = SourceLineWidth, height = CardLineWidth)
                .drawBehind {
                    drawUnderlineCurve(
                        curve = ShortUnderlineCurve,
                        topLeft = Offset.Zero,
                        width = size.width,
                        color = contentColors.accent,
                    )
                },
        )
        Text(
            text = source,
            color = contentColors.source,
            style = InklingTheme.typography.captionMd.breakingAtSpaces(),
            textAlign = TextAlign.Center,
            maxLines = SOURCE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Immutable
private data class QuoteFit(
    val style: TextStyle,
    val quoteMaxLines: Int,
    val thoughtMaxLines: Int,
)

private const val SHARE_CARD_RATIO = 280f / 350f
private const val FRAME_LINE_ALPHA = 0.45f
private const val CLOSING_MARK_DEGREES = 180f
private const val THOUGHT_MAX_LINES = 3
private const val SOURCE_MAX_LINES = 2
private val ShareCardWidth = 280.dp
private val CardLineWidth = 1.dp
private val QuoteMarkSize = 24.dp
private val SourceLineWidth = 56.dp
