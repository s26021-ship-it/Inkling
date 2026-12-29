package com.project.inkling.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 홈의 "최근에 모은 문장" 한 줄. 바깥 카드와 구분선은 화면이 그린다. */
@Composable
fun RecentQuoteRow(
    quote: String,
    bookTitle: String,
    author: String,
    coverColor: InklingCoverColor?,
    date: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverImage: BookCoverImage? = null,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val isLargeFont = isLargeFontScale()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(spacing.space16),
        verticalArrangement = Arrangement.spacedBy(spacing.space8),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.space16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCover(bookTitle, author, coverColor, BookCoverSize.Small, image = coverImage)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.space8),
            ) {
                Text(
                    text = quoteText(quote, InklingTheme.typography.quoteList),
                    color = colors.text.primary,
                    style = InklingTheme.typography.quoteList.breakingAtSpaces(),
                    maxLines = if (isLargeFont) LARGE_FONT_QUOTE_MAX_LINES else QUOTE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!isLargeFont) RecentQuoteSource(bookTitle = bookTitle, date = date)
            }
            Icon(
                painter = painterResource(InklingIcons.Forward),
                contentDescription = null,
                modifier = Modifier.size(ForwardIconSize),
                tint = colors.text.secondary,
            )
        }
        // 글꼴이 크면 표지 옆 자리가 날짜보다 좁아 날짜 중간에서 줄이 바뀐다.
        if (isLargeFont) RecentQuoteSource(bookTitle = bookTitle, date = date)
    }
}

/** 한 줄에 다 들어가지 않으면 날짜를 다음 줄로 내린다. */
@Composable
private fun RecentQuoteSource(bookTitle: String, date: String) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        Text(
            text = bookTitle,
            color = InklingTheme.colors.text.accent,
            style = InklingTheme.typography.labelSm,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = date,
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.captionMd,
        )
    }
}

private const val QUOTE_MAX_LINES = 2

// 한 줄에 몇 글자 못 들어가 두 줄로는 짧은 문장도 잘린다.
private const val LARGE_FONT_QUOTE_MAX_LINES = 4
private val ForwardIconSize = 20.dp
