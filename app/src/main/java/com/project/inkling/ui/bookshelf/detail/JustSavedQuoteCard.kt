package com.project.inkling.ui.bookshelf.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.UnderlinedQuote
import com.project.inkling.ui.component.UnderlinedQuoteStyle
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.reportSize
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 방금 저장한 문장 카드.
 *
 * [onAddThoughtClick]과 [onShareClick]이 모두 있을 때만 아래 동작 줄을 보여 준다.
 *
 * 밑줄 긋는 움직임을 없앴으므로 [isUnderlinePending], [isCovered], [onUnderlineStarted]는 쓰지 않는다.
 * 책 상세가 아직 넘기고 있어 남겼고, 다음 단계에서 책 상세의 상태와 함께 지운다.
 */
@Composable
internal fun JustSavedQuoteCard(
    text: String,
    detail: String,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAddThoughtClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null,
    isUnderlinePending: Boolean = false,
    isCovered: Boolean = false,
    onUnderlineStarted: () -> Unit = {},
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.lg
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface.card)
            .border(CardBorderWidth, colors.border.control, shape)
            .padding(CardBorderWidth),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(
                    start = spacing.space20,
                    top = QuoteTopPadding,
                    end = spacing.space20,
                    bottom = spacing.space16,
                ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuoteMark()
                Spacer(Modifier.weight(1f))
                JustSavedBadge()
            }
            UnderlinedQuote(
                text = text,
                style = UnderlinedQuoteStyle.Card,
                modifier = Modifier.padding(top = spacing.space4),
            )
            QuoteMark(
                Modifier
                    .align(Alignment.End)
                    .rotate(HALF_TURN_DEGREES),
            )
            Row(
                modifier = Modifier.padding(top = spacing.space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = detail,
                    modifier = Modifier.weight(1f),
                    color = colors.text.secondary,
                    style = InklingTheme.typography.captionMd.breakingAtSpaces(),
                )
                InklingIconButton(
                    icon = InklingIcons.More,
                    contentDescription = stringResource(R.string.quote_more),
                    onClick = onMoreClick,
                    modifier = Modifier.reportSize(MoreIconSize),
                    tint = colors.text.secondary,
                )
            }
        }
        if (onAddThoughtClick != null && onShareClick != null) {
            Row(
                Modifier
                    .height(IntrinsicSize.Min)
                    .background(colors.surface.tint),
            ) {
                CardAction(
                    icon = InklingIcons.Pen,
                    text = stringResource(R.string.bookshelf_add_thought),
                    onClick = onAddThoughtClick,
                    modifier = Modifier.weight(1f),
                )
                CardAction(
                    icon = InklingIcons.Share,
                    text = stringResource(R.string.bookshelf_share),
                    onClick = onShareClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuoteMark(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(InklingIcons.Quote),
        contentDescription = null,
        modifier = modifier.size(QuoteMarkSize),
        tint = InklingTheme.colors.text.disabled,
    )
}

@Composable
private fun JustSavedBadge() {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    Row(
        modifier = Modifier
            .background(colors.surface.selected, InklingTheme.shapes.full)
            .padding(
                start = spacing.space8,
                top = spacing.space4,
                end = BadgeEndPadding,
                bottom = spacing.space4,
            ),
        horizontalArrangement = Arrangement.spacedBy(spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Check),
            contentDescription = null,
            modifier = Modifier.size(BadgeIconSize),
            tint = colors.text.brand,
        )
        Text(
            text = stringResource(R.string.bookshelf_just_saved),
            color = colors.text.brand,
            style = InklingTheme.typography.captionSm,
        )
    }
}

@Composable
private fun CardAction(
    icon: Int,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = InklingTheme.colors.text.accent
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = ActionHeight)
            .padding(InklingTheme.spacing.space4),
        horizontalArrangement = Arrangement.spacedBy(ActionIconSpacing, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(ActionIconSize),
            tint = color,
        )
        Text(
            text = text,
            color = color,
            style = InklingTheme.typography.labelSmBold.breakingAtSpaces(),
        )
    }
}

private const val HALF_TURN_DEGREES = 180f
private val CardBorderWidth = 1.dp
private val QuoteTopPadding = 14.dp
private val QuoteMarkSize = 24.dp
private val BadgeEndPadding = 10.dp
private val BadgeIconSize = 14.dp
private val MoreIconSize = 24.dp
private val ActionHeight = 48.dp
private val ActionIconSize = 16.dp
private val ActionIconSpacing = 6.dp
