package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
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
    val spacing = InklingTheme.spacing
    val periodLabel = if (periodDays == null) {
        stringResource(R.string.reading_period)
    } else {
        stringResource(R.string.reading_period_days, periodDays.toString())
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .cardSurface()
            .padding(top = spacing.space8),
    ) {
        ReadingStatusButton(statusLabel = statusLabel, onClick = onStatusClick)
        SummaryCells(
            periodLabel = periodLabel,
            period = period,
            quoteCount = stringResource(R.string.collected_quote_count, quoteCount.toString()),
            modifier = Modifier.padding(
                start = spacing.space16,
                top = spacing.space8,
                end = spacing.space16,
                bottom = spacing.space16,
            ),
        )
        if (bookInfo != null) {
            Column(Modifier.padding(horizontal = spacing.space16)) {
                InklingDivider()
                bookInfo()
            }
        }
    }
}

/** 행 전체가 버튼 하나이고, 눌린 표시는 알약 안에만 보인다. */
@Composable
private fun ReadingStatusButton(statusLabel: String, onClick: () -> Unit) {
    val spacing = InklingTheme.spacing
    val rowInteractions = remember { MutableInteractionSource() }
    var rowCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var pillCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val pillInteractions = rememberMovedInteractions(rowInteractions) { pressPosition ->
        val row = rowCoordinates?.takeIf { it.isAttached }
        val pill = pillCoordinates?.takeIf { it.isAttached }
        if (row == null || pill == null) {
            Offset.Zero
        } else {
            // 알약 밖을 누르면 가장 가까운 가장자리에서 물결이 시작한다.
            val pillPosition = pill.localPositionOf(row, pressPosition)
            Offset(
                x = pillPosition.x.coerceIn(0f, pill.size.width.toFloat()),
                y = pillPosition.y.coerceIn(0f, pill.size.height.toFloat()),
            )
        }
    }
    val buttonModifier = Modifier
        .fillMaxWidth()
        .onPlaced { rowCoordinates = it }
        .clickable(
            interactionSource = rowInteractions,
            indication = null,
            onClickLabel = stringResource(R.string.reading_status_change_action),
            role = Role.Button,
            onClick = onClick,
        )
        .heightIn(min = StatusButtonMinHeight)
        .padding(horizontal = spacing.space16)
    val label: @Composable (Modifier) -> Unit = { labelModifier ->
        Text(
            text = stringResource(R.string.reading_status),
            modifier = labelModifier,
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.captionMd.breakingAtSpaces(),
        )
    }
    val pill: @Composable () -> Unit = {
        StatusPill(
            statusLabel = statusLabel,
            interactionSource = pillInteractions,
            modifier = Modifier.onPlaced { pillCoordinates = it },
        )
    }

    if (isLargeFontScale()) {
        Column(
            modifier = buttonModifier,
            verticalArrangement = Arrangement.spacedBy(spacing.space4, Alignment.CenterVertically),
        ) {
            label(Modifier)
            pill()
        }
    } else {
        Row(
            modifier = buttonModifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            label(Modifier.weight(1f))
            pill()
        }
    }
}

@Composable
private fun StatusPill(
    statusLabel: String,
    interactionSource: InteractionSource,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    Row(
        modifier = modifier
            .clip(InklingTheme.shapes.full)
            .background(colors.action.primary)
            .indication(interactionSource, ripple(color = colors.text.inverse))
            .heightIn(min = StatusPillMinHeight)
            .padding(
                start = spacing.space16,
                top = spacing.space4,
                end = spacing.space12,
                bottom = spacing.space4,
            ),
        horizontalArrangement = Arrangement.spacedBy(spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = statusLabel,
            modifier = Modifier.weight(1f, fill = false),
            color = colors.text.inverse,
            style = InklingTheme.typography.labelSmBold.breakingAtSpaces(),
        )
        Icon(
            painter = painterResource(InklingIcons.Down),
            contentDescription = null,
            modifier = Modifier.size(StatusIconSize),
            tint = colors.text.inverse,
        )
    }
}

/**
 * [source]의 누름을 다른 면에 보여 줄 때 쓴다. 물결은 누른 자리에서 시작하는데 그 자리가 원래 면 기준이라,
 * [movePosition]으로 옮기지 않으면 엉뚱한 곳에서 퍼진다.
 */
@Composable
private fun rememberMovedInteractions(
    source: InteractionSource,
    movePosition: (Offset) -> Offset,
): InteractionSource {
    val movedInteractions = remember { MutableInteractionSource() }
    LaunchedEffect(source) {
        val movedPresses = mutableMapOf<PressInteraction.Press, PressInteraction.Press>()
        source.interactions.collect { interaction ->
            val movedInteraction = when (interaction) {
                is PressInteraction.Press ->
                    PressInteraction.Press(movePosition(interaction.pressPosition))
                        .also { movedPresses[interaction] = it }

                is PressInteraction.Release ->
                    movedPresses.remove(interaction.press)?.let(PressInteraction::Release)

                is PressInteraction.Cancel ->
                    movedPresses.remove(interaction.press)?.let(PressInteraction::Cancel)

                else -> interaction
            }
            if (movedInteraction != null) movedInteractions.emit(movedInteraction)
        }
    }
    return movedInteractions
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

private val StatusButtonMinHeight = 48.dp
private val StatusPillMinHeight = 36.dp
private val StatusIconSize = 16.dp
private val SummaryDividerWidth = 1.dp
private val SummaryDividerHeight = 32.dp
