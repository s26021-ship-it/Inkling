package com.project.inkling.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 사진에서 담은 문장 한 줄. 간격 없이 쌓는다. 행을 누르면 그 문장으로 가고, X를 누르면 뺀다. */
@Composable
fun PickedQuoteRow(
    number: Int,
    quote: String,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PickedQuoteRowMinHeight),
        horizontalArrangement = Arrangement.spacedBy(PickedQuoteSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = PickedQuoteRowMinHeight),
            horizontalArrangement = Arrangement.spacedBy(PickedQuoteSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberBadge(number)
            Text(
                text = quoteText(quote, InklingTheme.typography.quoteSmall),
                color = InklingTheme.colors.text.primary,
                style = InklingTheme.typography.quoteSmall,
                maxLines = if (isLargeFontScale()) LARGE_FONT_QUOTE_MAX_LINES else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RemoveButton(number = number, onClick = onRemoveClick)
    }
}

/** 보이는 자리는 44dp 폭이고 아이콘이 행의 오른쪽 끝에 닿는다. 누르는 높이만 48dp로 넘친다. */
@Composable
private fun RemoveButton(number: Int, onClick: () -> Unit) {
    val description = stringResource(R.string.remove_picked_quote, number)
    Box(
        modifier = Modifier
            .width(PickedQuoteRowMinHeight)
            .reportHeight(PickedQuoteRowMinHeight)
            .height(IconButtonSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = RemoveRippleRadius),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Close),
            contentDescription = description,
            modifier = Modifier.size(RemoveIconSize),
            tint = InklingTheme.colors.text.primary,
        )
    }
}

private const val LARGE_FONT_QUOTE_MAX_LINES = 2
private val PickedQuoteRowMinHeight = 44.dp
private val PickedQuoteSpacing = 10.dp
private val RemoveIconSize = 18.dp
private val RemoveRippleRadius = 20.dp
