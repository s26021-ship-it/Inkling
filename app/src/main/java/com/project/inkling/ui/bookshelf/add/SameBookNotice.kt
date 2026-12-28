package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.BookCover
import com.project.inkling.ui.component.BookCoverSize
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingTheme

/** 제목과 저자가 같은 책이 책장에 있다고 알린다. */
@Composable
internal fun SameBookNotice(sameBook: SameBook, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val titleStyle = InklingTheme.typography.labelSmBold.breakingAtSpaces()
    val detailStyle = InklingTheme.typography.captionMd.breakingAtSpaces()
    val owner = listOfNotNull(sameBook.author, sameBook.publisher)
        .filter(String::isNotBlank)
        .joinToString()
    val quoteCount = stringResource(
        R.string.book_add_same_book_quote_count,
        sameBook.quoteCount.toString(),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface.selected, InklingTheme.shapes.md)
            .padding(spacing.space12),
        horizontalArrangement = Arrangement.spacedBy(spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(
            title = sameBook.title,
            author = sameBook.author,
            color = sameBook.coverColor.toInklingCoverColor(),
            image = sameBook.coverImage,
            size = BookCoverSize.XSmall,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.book_add_same_book),
                modifier = Modifier.snapToLineHeight(titleStyle),
                color = colors.text.primary,
                style = titleStyle,
            )
            Text(
                text = listOf(owner, quoteCount).filter(String::isNotBlank).joinToString(" · "),
                modifier = Modifier.snapToLineHeight(detailStyle),
                color = colors.text.secondary,
                style = detailStyle,
            )
        }
    }
}
