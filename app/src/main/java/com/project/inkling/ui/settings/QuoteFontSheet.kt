package com.project.inkling.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.rememberSheetChoice
import com.project.inkling.ui.format.labelRes
import com.project.inkling.ui.format.toInklingQuoteTypeface
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingQuoteTheme
import com.project.inkling.ui.theme.InklingTheme

/** 문장 글꼴 시트. 다른 글꼴을 누르면 바로 바꾸고 닫는다. 쓰던 글꼴을 누르면 닫기만 한다. */
@Composable
internal fun QuoteFontSheet(
    selectedFont: QuoteFont,
    onFontSelected: (QuoteFont) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val choice = rememberSheetChoice<QuoteFont>()
    InklingSheet(
        title = stringResource(R.string.quote_font),
        onDismissRequest = onDismissRequest,
        contentSpacing = InklingTheme.spacing.space12,
        // 누르면 바로 저장하므로 설정 행을 두 번 누른 탭이 글꼴을 바꾸지 않게 한다.
        ignoresTapsAfterOpening = true,
    ) { close ->
        QuoteFontContent(
            selectedFont = selectedFont,
            onFontClick = { font ->
                if (choice.choose(font)) {
                    if (font != selectedFont) onFontSelected(font)
                    close()
                }
            },
            modifier = choice.tracker,
        )
    }
}

@Composable
internal fun QuoteFontContent(
    selectedFont: QuoteFont,
    onFontClick: (QuoteFont) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
    ) {
        QuoteFont.entries.forEach { font ->
            QuoteFontRow(
                font = font,
                selected = font == selectedFont,
                onClick = { onFontClick(font) },
            )
        }
    }
}

@Composable
private fun QuoteFontRow(font: QuoteFont, selected: Boolean, onClick: () -> Unit) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    val spacing = InklingTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.md)
            .background(if (selected) colors.surface.tint else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = FontRowMinHeight)
            .padding(horizontal = spacing.space16, vertical = spacing.space8),
        horizontalArrangement = Arrangement.spacedBy(spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(font.labelRes),
                color = if (selected) colors.text.primary else colors.text.secondary,
                style = if (selected) typography.labelSmBold else typography.captionMd,
            )
            InklingQuoteTheme(font.toInklingQuoteTypeface()) {
                Text(
                    text = stringResource(R.string.quote_font_sample),
                    // 줄마다 같은 문장이라 화면 읽기에서는 글꼴 이름만 읽는다.
                    modifier = Modifier.clearAndSetSemantics {},
                    color = colors.text.primary,
                    style = InklingTheme.typography.quoteList.breakingAtSpaces(),
                )
            }
        }
        // 고르지 않은 줄도 같은 자리를 비워 예문의 줄이 바뀌지 않게 한다.
        Box(Modifier.size(CheckIconSize)) {
            if (selected) {
                Icon(
                    painter = painterResource(InklingIcons.Check),
                    contentDescription = null,
                    modifier = Modifier.size(CheckIconSize),
                    tint = colors.text.primary,
                )
            }
        }
    }
}

private val FontRowMinHeight = 64.dp
private val CheckIconSize = 20.dp
