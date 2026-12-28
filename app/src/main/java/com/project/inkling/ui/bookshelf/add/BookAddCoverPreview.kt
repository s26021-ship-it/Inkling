package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.domain.CoverColor
import com.project.inkling.ui.component.BookCoverPreview
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingTheme

/** 직접 등록의 표지 미리보기. 옅은 바탕의 선반 위에 큰 표지를 세운다. */
@Composable
internal fun BookAddCoverPreview(
    title: String,
    author: String,
    coverColor: CoverColor?,
    coverImage: BookCoverImage?,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.lg)
            .background(colors.surface.tint),
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(ShelfHeight)
                .background(colors.surface.coverPlaceholder),
        )
        BookCoverPreview(
            title = title.ifBlank { stringResource(R.string.book_add_cover_title) },
            author = author.ifBlank { stringResource(R.string.book_add_cover_author) },
            color = coverColor.toInklingCoverColor(),
            image = coverImage,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(
                    top = InklingTheme.spacing.space24,
                    bottom = InklingTheme.spacing.space20,
                ),
        )
    }
}

private val ShelfHeight = 36.dp
