package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 누르면 책을 고르는 칸. [title]이 null이면 아직 고르지 않은 빈 값이다. [page]는 "98쪽" 같은 글자다. */
@Composable
fun BookSelectField(
    title: String?,
    author: String,
    coverColor: InklingCoverColor?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    page: String? = null,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.md
    val isEmpty = title == null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface.card)
            .border(
                width = FieldBorderWidth,
                color = if (isEmpty) colors.border.strong else colors.border.default,
                shape = shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = BookSelectFieldMinHeight)
            .padding(
                start = FieldBorderWidth + if (isEmpty) spacing.space16 else spacing.space12,
                top = spacing.space8,
                end = FieldBorderWidth + spacing.space12,
                bottom = spacing.space8,
            ),
        horizontalArrangement = Arrangement.spacedBy(spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (title == null) {
            EmptySelection()
        } else {
            BookCover(title, author, coverColor, BookCoverSize.XSmall)
            BookText(
                title = title,
                author = author,
                modifier = Modifier.weight(1f),
                titleMaxLines = if (isLargeFontScale()) {
                    LARGE_FONT_TITLE_MAX_LINES
                } else {
                    BOOK_TEXT_MAX_LINES
                },
            )
            if (page != null) {
                Text(
                    text = page,
                    color = colors.text.accent,
                    style = InklingTheme.typography.labelSm,
                )
            }
        }
        Icon(
            painter = painterResource(InklingIcons.Down),
            contentDescription = null,
            modifier = Modifier.size(FieldIconSize),
            tint = colors.text.secondary,
        )
    }
}

@Composable
private fun RowScope.EmptySelection() {
    val contentColor = InklingTheme.colors.text.accent
    Icon(
        painter = painterResource(InklingIcons.Books),
        contentDescription = null,
        modifier = Modifier.size(FieldIconSize),
        tint = contentColor,
    )
    Text(
        text = stringResource(R.string.choose_book),
        modifier = Modifier.weight(1f),
        color = contentColor,
        style = InklingTheme.typography.labelSmBold.breakingAtSpaces(),
    )
}

private const val LARGE_FONT_TITLE_MAX_LINES = 3
private val BookSelectFieldMinHeight = 60.dp
