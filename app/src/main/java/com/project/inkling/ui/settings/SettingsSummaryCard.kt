package com.project.inkling.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingTheme

/** 올해 읽은 책과 모은 문장 수. 글꼴을 키우거나 숫자가 칸보다 넓으면 세 칸을 위아래로 쌓는다. */
@Composable
internal fun SettingsSummaryCard(
    finishedBookCount: Int,
    quoteCount: Int,
    monthlyQuoteCount: Int,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    val summaries = listOf(
        stringResource(R.string.settings_finished_book_count, finishedBookCount.toString()) to
            stringResource(R.string.settings_finished_book_label),
        stringResource(R.string.settings_quote_count, quoteCount.toString()) to
            stringResource(R.string.settings_quote_label),
        stringResource(R.string.settings_quote_count, monthlyQuoteCount.toString()) to
            stringResource(R.string.settings_monthly_quote_label),
    )
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(InklingTheme.colors.bg.brand, InklingTheme.shapes.lg)
            .padding(spacing.space20),
    ) {
        val dividerWidth = with(LocalDensity.current) { SummaryDividerWidth.roundToPx() }
        val cellWidth = (constraints.maxWidth - 2 * dividerWidth) / summaries.size
        // 띄어쓰기가 없는 숫자는 칸보다 넓으면 "1234"와 "개"로 갈라지므로 세로로 쌓는다.
        val isStacked = isLargeFontScale() ||
            !countsFitIn(cellWidth, summaries.map { (count, _) -> count })

        if (isStacked) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.space16)) {
                summaries.forEach { (count, label) ->
                    SummaryCell(count, label, Modifier.fillMaxWidth())
                }
            }
        } else {
            // 라벨이 두 줄인 칸이 있어도 숫자 높이가 맞도록 칸은 위로 맞춘다.
            Row(verticalAlignment = Alignment.Top) {
                summaries.forEachIndexed { index, (count, label) ->
                    if (index > 0) SummaryDivider(Modifier.align(Alignment.CenterVertically))
                    SummaryCell(count, label, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun countsFitIn(widthPx: Int, counts: List<String>): Boolean {
    val textMeasurer = rememberTextMeasurer()
    val countStyle = InklingTheme.typography.numberRating.breakingAtSpaces()
    return counts.all { count ->
        textMeasurer.measure(count, countStyle, softWrap = false).size.width <= widthPx
    }
}

@Composable
private fun SummaryCell(count: String, label: String, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = count,
            modifier = Modifier.snapToLineHeight(InklingTheme.typography.numberRating),
            color = colors.text.inverse,
            style = InklingTheme.typography.numberRating.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            modifier = Modifier.snapToLineHeight(InklingTheme.typography.captionMd),
            color = colors.text.inverseSecondary,
            style = InklingTheme.typography.captionMd.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SummaryDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = SummaryDividerWidth, height = SummaryDividerHeight)
            .background(InklingTheme.colors.decoration.underline),
    )
}

private val SummaryDividerWidth = 1.dp
private val SummaryDividerHeight = 32.dp
