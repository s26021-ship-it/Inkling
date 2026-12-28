package com.project.inkling.ui.bookshelf.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.component.BookCover
import com.project.inkling.ui.component.BookCoverSize
import com.project.inkling.ui.component.FieldBorderWidth
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.fieldContainer
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingTheme

/** 감상 기록과 책 정보 고치기 위쪽의 작은 표지 카드. */
@Composable
internal fun BookSummaryCard(
    coverTitle: String,
    coverAuthor: String,
    coverColor: InklingCoverColor?,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    coverImage: BookCoverImage? = null,
) {
    val spacing = InklingTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .fieldContainer()
            .padding(
                start = spacing.space12 + FieldBorderWidth,
                top = spacing.space12 + FieldBorderWidth,
                end = spacing.space16 + FieldBorderWidth,
                bottom = spacing.space12 + FieldBorderWidth,
            )
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(
            title = coverTitle,
            author = coverAuthor,
            color = coverColor,
            image = coverImage,
            size = BookCoverSize.Small,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = InklingTheme.colors.text.primary,
                style = InklingTheme.typography.labelMd.breakingAtSpaces(),
            )
            Text(
                text = description,
                color = InklingTheme.colors.text.secondary,
                style = InklingTheme.typography.captionMd.breakingAtSpaces(),
            )
        }
    }
}
