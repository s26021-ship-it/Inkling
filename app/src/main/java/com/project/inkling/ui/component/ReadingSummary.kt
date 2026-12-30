package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme

/**
 * 책 상세의 읽은 기간과 모은 문장 수.
 *
 * [period]는 "2026.11.2–2026.11.20", "2026.11.2부터", "없음"처럼 화면이 만든 글이다. [bookInfo]를 넘기면
 * 같은 카드 아래에 구분선과 함께 이어 붙인다.
 */
@Composable
fun ReadingSummary(
    period: String,
    quoteCount: Int,
    modifier: Modifier = Modifier,
    periodDays: Int? = null,
    bookInfo: (@Composable () -> Unit)? = null,
) {
    val spacing = InklingTheme.spacing
    val periodLabel = if (periodDays == null) {
        stringResource(R.string.reading_period)
    } else {
        stringResource(R.string.reading_period_days, periodDays.toString())
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .cardSurface(),
    ) {
        SummaryCells(
            periodLabel = periodLabel,
            period = period,
            quoteCount = stringResource(R.string.collected_quote_count, quoteCount.toString()),
            modifier = Modifier.padding(spacing.space16),
        )
        if (bookInfo != null) {
            Column(Modifier.padding(horizontal = spacing.space16)) {
                InklingDivider()
                bookInfo()
            }
        }
    }
}

/** 읽은 기간과 모은 문장. 가로로 놓을 폭이 모자라거나 글꼴이 크면 세로로 쌓는다. */
@Composable
private fun SummaryCells(
    periodLabel: String,
    period: String,
    quoteCount: String,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    val quotesLabel = stringResource(R.string.collected_quotes)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val periodWidth = periodCellWidth(
            totalWidth = maxWidth,
            periodLabel = periodLabel,
            period = period,
            quotesLabel = quotesLabel,
            quoteCount = quoteCount,
        )
        if (periodWidth == null) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
                SummaryCell(label = periodLabel, value = period)
                SummaryCell(label = quotesLabel, value = quoteCount)
            }
        } else {
            Row {
                SummaryCell(
                    label = periodLabel,
                    value = period,
                    modifier = Modifier.width(periodWidth),
                )
                Spacer(
                    Modifier
                        .align(Alignment.CenterVertically)
                        .size(width = SummaryDividerWidth, height = SummaryDividerHeight)
                        .background(InklingTheme.colors.border.default),
                )
                SummaryCell(
                    label = quotesLabel,
                    value = quoteCount,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = spacing.space12),
                )
            }
        }
    }
}

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
    ) {
        Text(
            text = label,
            color = colors.text.secondary,
            style = typography.captionMd.breakingAtSpaces(),
        )
        Text(
            text = value.withBreakAfterDash(),
            modifier = Modifier.semantics { text = AnnotatedString(value) },
            color = colors.text.primary,
            style = typography.numberMd.breakingAtSpaces(),
        )
    }
}

/**
 * 읽은 기간과 모은 문장을 가로로 놓을 때 읽은 기간 칸의 폭. 기간이 반 칸에 한 줄로 들어가면 반씩 나누고,
 * 모자라면 글에 맞춰 나눈다. 그래도 모자랄 때만 기간을 두 줄로 쓰고 같은 순서로 나눈다.
 *
 * 글꼴이 크거나 그래도 모자라면 null이고, 세로로 쌓는다.
 */
@Composable
private fun periodCellWidth(
    totalWidth: Dp,
    periodLabel: String,
    period: String,
    quotesLabel: String,
    quoteCount: String,
): Dp? {
    if (isLargeFontScale()) return null
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val valueStyle = InklingTheme.typography.numberMd
    val labelStyle = InklingTheme.typography.captionMd
    fun textWidth(text: String, style: TextStyle): Dp = with(density) {
        textMeasurer.measure(text, style, softWrap = false).size.width.toDp()
    }

    val spacing = InklingTheme.spacing
    val cellsWidth = totalWidth - SummaryDividerWidth
    val halfWidth = cellsWidth / 2
    // 칸 폭을 픽셀에 맞추며 줄어도 글이 접히지 않게 space4를 더 둔다.
    val quotesWidth = spacing.space12 + spacing.space4 +
        maxOf(textWidth(quotesLabel, labelStyle), textWidth(quoteCount, valueStyle))
    fun widthFor(periodTextWidth: Dp): Dp? {
        // 기간과 세로선 사이도 세로선 뒤와 같게 띄운다.
        val periodWidth = spacing.space12 +
            maxOf(textWidth(periodLabel, labelStyle), periodTextWidth)
        val spareWidth = cellsWidth - periodWidth - quotesWidth
        return when {
            maxOf(periodWidth, quotesWidth) <= halfWidth -> halfWidth
            spareWidth >= 0.dp -> periodWidth + spareWidth / 2
            else -> null
        }
    }

    val brokenPeriodWidth = period.withBreakAfterDash()
        .split(ZERO_WIDTH_SPACE)
        .maxOf { textWidth(it, valueStyle) }
    return widthFor(textWidth(period, valueStyle)) ?: widthFor(brokenPeriodWidth)
}

// 좁은 칸에서 날짜 중간이 아니라 줄표 뒤에서 줄을 바꾼다.
private fun String.withBreakAfterDash(): String = replace("–", "–$ZERO_WIDTH_SPACE")

private val SummaryDividerWidth = 1.dp
private val SummaryDividerHeight = 32.dp
