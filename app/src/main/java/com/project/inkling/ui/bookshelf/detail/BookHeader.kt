package com.project.inkling.ui.bookshelf.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.project.inkling.R
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.readingDays
import com.project.inkling.ui.component.BookCover
import com.project.inkling.ui.component.BookCoverSize
import com.project.inkling.ui.component.BookInfoSection
import com.project.inkling.ui.component.RatingStars
import com.project.inkling.ui.component.ReadingStatusChip
import com.project.inkling.ui.component.ReadingSummary
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.ratingText
import com.project.inkling.ui.format.labelRes
import com.project.inkling.ui.format.publicationText
import com.project.inkling.ui.format.readingPeriodText
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingTheme

/** 책 상세 위쪽의 표지, 서지, 별점, 독서 상태, 독서 요약과 책 정보 묶음. */
@Composable
internal fun BookHeader(
    book: BookDetailBook,
    quoteCount: Int,
    isInfoExpanded: Boolean,
    onInfoExpandedChange: (Boolean) -> Unit,
    onStatusClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space24),
    ) {
        BookIdentity(book = book, onStatusClick = onStatusClick)
        ReadingSummary(
            period = readingPeriodText(book.startDate, book.endDate),
            quoteCount = quoteCount,
            periodDays = readingDays(book.startDate, book.endDate),
        ) {
            BookInfoSection(
                isExpanded = isInfoExpanded,
                onExpandedChange = onInfoExpandedChange,
                description = book.description,
                publisher = book.publisher,
                publishYear = book.publishYear,
                pageCount = book.pageCount,
                isbn = book.isbn,
            )
        }
    }
}

@Composable
private fun BookIdentity(book: BookDetailBook, onStatusClick: () -> Unit) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(
            title = book.title,
            author = book.author,
            color = book.coverColor.toInklingCoverColor(),
            image = book.coverImage,
            size = BookCoverSize.Large,
            // 글이 표지보다 높으면 윗선을 맞추고, 낮으면 글만 표지의 가운데에 온다.
            modifier = Modifier.align(Alignment.Top),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.space12),
        ) {
            Column {
                Text(
                    text = book.title,
                    modifier = Modifier.semantics { heading() },
                    color = colors.text.primary,
                    style = typography.titleScreen.breakingAtSpaces(),
                )
                Text(
                    text = book.author.ifBlank { stringResource(R.string.unknown_author) },
                    color = colors.text.secondary,
                    style = typography.bodyMd.breakingAtSpaces(),
                )
                val publication = if (book.source == BookSource.MANUAL) {
                    stringResource(R.string.bookshelf_manual_book)
                } else {
                    publicationText(book.publisher, book.publishYear)
                }
                if (publication != null) {
                    Text(
                        text = publication,
                        color = colors.text.secondary,
                        style = typography.captionMd.breakingAtSpaces(),
                    )
                }
            }
            BookRating(book.rating)
            ReadingStatusChip(
                statusLabel = stringResource(book.status.labelRes),
                onClick = onStatusClick,
            )
        }
    }
}

@Composable
private fun BookRating(rating: Int?) {
    if (rating == null) {
        Text(
            text = stringResource(R.string.bookshelf_no_rating),
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.captionMd.breakingAtSpaces(),
        )
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RatingStars(rating)
            // 별이 점수를 읽어 주므로 숫자는 다시 읽지 않는다.
            Text(
                text = ratingText(rating),
                modifier = Modifier.clearAndSetSemantics {},
                color = InklingTheme.colors.text.primary,
                style = InklingTheme.typography.labelMd,
            )
        }
    }
}
