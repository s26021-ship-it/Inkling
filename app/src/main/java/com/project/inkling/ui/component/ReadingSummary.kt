package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 책 상세의 독서 상태, 읽은 기간, 모은 문장 수.
 *
 * [period]는 "2026.11.2–2026.11.20", "2026.11.2부터", "없음"처럼 화면이 만든 글이다. [bookInfo]를 넘기면
 * 같은 카드 아래에 구분선과 함께 이어 붙인다.
 */
@Composable
fun ReadingSummary(
    statusLabel: String,
    period: String,
    quoteCount: Int,
    onStatusClick: () -> Unit,
    modifier: Modifier = Modifier,
    periodDays: Int? = null,
    bookInfo: (@Composable () -> Unit)? = null,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val periodLabel = if (periodDays == null) {
        stringResource(R.string.reading_period)
    } else {
        stringResource(R.string.reading_period_days, periodDays.toString())
    }
    val quoteCountText = stringResource(R.string.collected_quote_count, quoteCount.toString())
    val status: @Composable (Modifier, SummaryCells?) -> Unit = { cellModifier, cells ->
        SummaryCell(
            label = stringResource(R.string.reading_status),
            value = statusLabel,
            showsDownIcon = true,
            modifier = cellModifier.clickable(role = Role.Button, onClick = onStatusClick),
            cells = cells,
        )
    }
    val periodCell: @Composable (Modifier, SummaryCells?) -> Unit = { cellModifier, cells ->
        SummaryCell(periodLabel, period, cellModifier, cells)
    }
    val quotes: @Composable (Modifier, SummaryCells?) -> Unit = { cellModifier, cells ->
        SummaryCell(
            label = stringResource(R.string.collected_quotes),
            value = quoteCountText,
            modifier = cellModifier,
            cells = cells,
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.md)
            .background(colors.surface.tint),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cells = summaryCells(
                totalWidth = maxWidth - spacing.space8 * 2,
                statusLabel = statusLabel,
                periodLabel = periodLabel,
                period = period,
                quoteCount = quoteCountText,
            )
            if (cells == null) {
                Column(Modifier.padding(horizontal = spacing.space8, vertical = spacing.space4)) {
                    listOf(status, periodCell, quotes).forEach { cell ->
                        cell(Modifier.fillMaxWidth(), null)
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .padding(horizontal = spacing.space8)
                        .heightIn(min = SummaryMinHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val (statusModifier, periodModifier, quotesModifier) = cells.widths.map { width ->
                        Modifier
                            .width(width)
                            .heightIn(min = SummaryMinHeight)
                    }
                    status(statusModifier, cells)
                    periodCell(periodModifier.summaryDivider(colors.border.control), cells)
                    quotes(quotesModifier.summaryDivider(colors.border.control), cells)
                }
            }
        }
        if (bookInfo != null) {
            Column(Modifier.padding(horizontal = spacing.space16)) {
                InklingDivider(color = colors.surface.selected)
                bookInfo()
            }
        }
    }
}

/** [cells]의 값 높이와 여백을 세 칸이 함께 써서, 한 칸의 값만 두 줄이어도 라벨 높이가 맞는다. */
@Composable
private fun SummaryCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    cells: SummaryCells? = null,
    showsDownIcon: Boolean = false,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .padding(vertical = spacing.space4 + (cells?.extraPadding ?: 0.dp)),
        verticalArrangement = Arrangement.spacedBy(spacing.space4, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = colors.text.secondary,
            style = typography.captionMd.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier
                .heightIn(min = cells?.valueHeight ?: 0.dp)
                .wrapContentHeight(Alignment.Top),
            horizontalArrangement = Arrangement.spacedBy(StatusIconSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value.withBreakAfterDash(),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { text = AnnotatedString(value) },
                color = colors.text.primary,
                style = typography.numberMd.breakingAtSpaces(),
                textAlign = TextAlign.Center,
            )
            if (showsDownIcon) {
                Icon(
                    painter = painterResource(InklingIcons.Down),
                    contentDescription = null,
                    modifier = Modifier.size(StatusIconSize),
                    tint = colors.text.primary,
                )
            }
        }
    }
}

@Immutable
private data class SummaryCells(
    val widths: List<Dp>,
    val valueHeight: Dp,
    val extraPadding: Dp,
)

/**
 * 독서 상태, 읽은 기간, 모은 문장을 가로로 놓을 때의 칸. 기간이 한 줄에 들어가면 셋을 같게 나누고, 모자라면
 * 글에 맞춰 나눈다. 그래도 모자랄 때만 기간을 두 줄로 쓰고 같은 순서로 나눈다.
 *
 * 글꼴이 크거나 그래도 모자라면 null이고, 세로로 쌓는다.
 */
@Composable
private fun summaryCells(
    totalWidth: Dp,
    statusLabel: String,
    periodLabel: String,
    period: String,
    quoteCount: String,
): SummaryCells? {
    if (isLargeFontScale()) return null
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val valueStyle = InklingTheme.typography.numberMd
    val labelStyle = InklingTheme.typography.captionMd
    fun textWidth(text: String, style: TextStyle): Dp = with(density) {
        textMeasurer.measure(text, style, softWrap = false).size.width.toDp()
    }

    val statusWidth = maxOf(
        textWidth(statusLabel, valueStyle) + StatusIconSpacing + StatusIconSize,
        textWidth(stringResource(R.string.reading_status), labelStyle),
    )
    val periodLabelWidth = textWidth(periodLabel, labelStyle)
    val oneLinePeriodWidth = textWidth(period, valueStyle)
    val brokenPeriodWidth = period.withBreakAfterDash()
        .split(ZERO_WIDTH_SPACE)
        .maxOf { textWidth(it, valueStyle) }
    val quotesWidth = maxOf(
        textWidth(quoteCount, valueStyle),
        textWidth(stringResource(R.string.collected_quotes), labelStyle),
    )
    val cellInset = InklingTheme.spacing.space4
    fun neededWidths(periodWidth: Dp): List<Dp> =
        listOf(statusWidth, maxOf(periodLabelWidth, periodWidth), quotesWidth)
            .map { it + cellInset }

    val brokenWidths = neededWidths(brokenPeriodWidth)
    val equalWidths = brokenWidths.map { totalWidth / brokenWidths.size }
        .takeIf { equal -> brokenWidths.zip(equal).all { (needed, width) -> needed <= width } }
    val widths = equalWidths?.takeIf { oneLinePeriodWidth <= it[1] }
        ?: neededWidths(oneLinePeriodWidth).spreadOver(totalWidth)
        ?: equalWidths
        ?: brokenWidths.spreadOver(totalWidth)
        ?: return null
    val isPeriodOneLine = oneLinePeriodWidth <= widths[1]
    return if (isPeriodOneLine) {
        SummaryCells(widths, valueHeight = 0.dp, extraPadding = 0.dp)
    } else {
        SummaryCells(
            widths = widths,
            valueHeight = with(density) { (textLineHeightPx(valueStyle) * 2).toDp() },
            // 한 줄일 때 80dp 안에 남는 위아래 여백과 같게 한다.
            extraPadding = InklingTheme.spacing.space12,
        )
    }
}

/** 남는 폭을 칸마다 똑같이 더한다. 모자라면 null이다. */
private fun List<Dp>.spreadOver(totalWidth: Dp): List<Dp>? {
    val spareWidth = totalWidth - fold(0.dp) { sum, width -> sum + width }
    return if (spareWidth >= 0.dp) map { it + spareWidth / size } else null
}

// 좁은 칸에서 날짜 중간이 아니라 줄표 뒤에서 줄을 바꾼다.
private fun String.withBreakAfterDash(): String = replace("–", "–$ZERO_WIDTH_SPACE")

/** 칸의 왼쪽 경계에 세로선을 긋는다. 폭을 차지하지 않아 칸 폭 계산에 영향을 주지 않는다. */
private fun Modifier.summaryDivider(color: Color): Modifier = drawBehind {
    val dividerHeight = SummaryDividerHeight.toPx()
    val dividerWidth = SummaryDividerWidth.toPx()
    drawRect(
        color = color,
        topLeft = Offset(-dividerWidth / 2, (size.height - dividerHeight) / 2),
        size = Size(dividerWidth, dividerHeight),
        alpha = SUMMARY_DIVIDER_ALPHA,
    )
}

private const val SUMMARY_DIVIDER_ALPHA = 0.4f
private val SummaryMinHeight = 80.dp
private val SummaryDividerWidth = 1.dp
private val SummaryDividerHeight = 32.dp
private val StatusIconSize = 16.dp
private val StatusIconSpacing = 2.dp
