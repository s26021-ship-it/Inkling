package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme

/** 책 행, 선택 칸, 책 띠가 함께 쓰는 제목과 저자. [detail]은 저자 아래 한 줄이다. */
@Composable
internal fun BookText(
    title: String,
    author: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    titleMaxLines: Int = BOOK_TEXT_MAX_LINES,
    authorMaxLines: Int = BOOK_TEXT_MAX_LINES,
    titleColor: Color = InklingTheme.colors.text.primary,
    secondaryColor: Color = InklingTheme.colors.text.secondary,
) {
    val typography = InklingTheme.typography
    Column(modifier = modifier) {
        Text(
            text = title,
            color = titleColor,
            style = typography.labelMd.breakingAtSpaces(),
            maxLines = titleMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = author.ifBlank { stringResource(R.string.unknown_author) },
            color = secondaryColor,
            style = typography.captionMd.breakingAtSpaces(),
            maxLines = authorMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (!detail.isNullOrBlank()) {
            Text(
                text = detail,
                color = secondaryColor,
                style = typography.captionMd.breakingAtSpaces(),
                maxLines = BOOK_TEXT_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal const val BOOK_TEXT_MAX_LINES = 2
