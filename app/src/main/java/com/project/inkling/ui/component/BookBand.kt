package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 문장을 담을 책과 쪽수를 고르는 띠. [title]이 null이면 아직 책을 고르지 않은 빈 값이다.
 *
 * 띠를 누르면 책을 고르고, 쪽수 칸은 따로 입력한다. 카드 안이 아니라 따로 쓸 때는
 * [shape]를 넘겨 테두리를 두른다.
 */
@Composable
fun BookBand(
    title: String?,
    author: String,
    coverColor: InklingCoverColor?,
    pageState: TextFieldState,
    onBookClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    coverImage: BookCoverImage? = null,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val bandModifier = modifier
        .fillMaxWidth()
        .then(if (shape == null) Modifier else Modifier.clip(shape))
        .background(colors.surface.card)
        .then(
            if (shape == null) {
                Modifier
            } else {
                Modifier.border(FieldBorderWidth, colors.border.default, shape)
            },
        )
    if (isLargeFontScale()) {
        Column(modifier = bandModifier.padding(end = spacing.space16, bottom = spacing.space16)) {
            SelectedBook(
                title = title,
                author = author,
                coverColor = coverColor,
                coverImage = coverImage,
                onClick = onBookClick,
                modifier = Modifier.fillMaxWidth(),
            )
            PageField(state = pageState, modifier = Modifier.align(Alignment.End))
        }
    } else {
        Row(
            modifier = bandModifier.padding(end = spacing.space16),
            horizontalArrangement = Arrangement.spacedBy(spacing.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectedBook(
                title = title,
                author = author,
                coverColor = coverColor,
                coverImage = coverImage,
                onClick = onBookClick,
                modifier = Modifier.weight(1f),
            )
            PageField(state = pageState)
        }
    }
}

@Composable
private fun SelectedBook(
    title: String?,
    author: String,
    coverColor: InklingCoverColor?,
    coverImage: BookCoverImage?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    // 안내는 잘리면 뜻을 알 수 없어 다 보인다.
    val textMaxLines = if (title == null) Int.MAX_VALUE else BOOK_TEXT_MAX_LINES
    Row(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = BookBandMinHeight)
            .padding(start = spacing.space20, top = spacing.space8, bottom = spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (title == null) {
            EmptyCover()
        } else {
            BookCover(
                title = title,
                author = author,
                color = coverColor,
                image = coverImage,
                size = BookCoverSize.Small,
            )
        }
        BookText(
            title = title ?: stringResource(R.string.choose_book),
            author = if (title == null) stringResource(R.string.choose_book_guide) else author,
            modifier = Modifier
                .weight(1f)
                .padding(start = spacing.space12, end = spacing.space4),
            titleMaxLines = textMaxLines,
            authorMaxLines = textMaxLines,
            titleColor = if (title == null) colors.text.accent else colors.text.primary,
        )
        Icon(
            painter = painterResource(InklingIcons.Down),
            contentDescription = null,
            modifier = Modifier.size(BandIconSize),
            tint = if (title == null) colors.text.accent else colors.text.secondary,
        )
    }
}

@Composable
private fun EmptyCover() {
    val colors = InklingTheme.colors
    Box(
        modifier = Modifier
            .size(width = BookCoverSize.Small.width, height = BookCoverSize.Small.height)
            .background(colors.surface.selected, InklingTheme.shapes.xs)
            .dashedBorder(
                color = colors.text.accent,
                cornerRadius = EmptyCoverCornerRadius,
                dashLength = EmptyCoverDashLength,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Books),
            contentDescription = null,
            modifier = Modifier.size(EmptyCoverIconSize),
            tint = colors.text.brand,
        )
    }
}

internal val BookBandMinHeight = 88.dp
private val BandIconSize = 20.dp
private val EmptyCoverIconSize = 24.dp
private val EmptyCoverCornerRadius = 4.dp
private val EmptyCoverDashLength = 4.dp
