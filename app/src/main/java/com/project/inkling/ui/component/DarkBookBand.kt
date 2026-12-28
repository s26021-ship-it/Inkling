package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 문장 상세의 네이비 카드 아래에 붙는 책 띠. 누르면 책 상세로 간다.
 *
 * 표지가 띠 위로 16dp 튀어나온다. 띠 바로 위의 내용이 그 자리를 비워 두고, 이 띠만 따로 자르지 않는다.
 *
 * @param detail "98쪽 · 2026년 11월 12일에 밑줄"처럼 화면이 만든 글.
 */
@Composable
fun DarkBookBand(
    title: String,
    author: String,
    coverColor: InklingCoverColor?,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    coverImage: BookCoverImage? = null,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val isLargeFont = isLargeFontScale()
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.card.night.background)
                .darkSurfaceClick(onClick = onClick)
                .heightIn(min = BookBandMinHeight)
                .padding(
                    start = spacing.space20,
                    top = spacing.space12,
                    end = spacing.space20,
                    bottom = spacing.space12,
                ),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                modifier = Modifier.padding(start = BookCoverSize.Medium.width + spacing.space16),
                horizontalArrangement = Arrangement.spacedBy(spacing.space12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    BookText(
                        title = title,
                        author = author,
                        titleColor = colors.text.inverse,
                        secondaryColor = colors.text.inverseSecondary,
                    )
                    if (!isLargeFont) BandDetail(detail)
                }
                Icon(
                    painter = painterResource(InklingIcons.Forward),
                    contentDescription = null,
                    modifier = Modifier.size(ForwardIconSize),
                    tint = colors.text.disabled,
                )
            }
            // 글꼴이 크면 표지 옆 자리가 날짜보다 좁아 날짜 중간에서 줄이 바뀐다.
            if (isLargeFont) BandDetail(detail)
        }
        BookCover(
            title = title,
            author = author,
            color = coverColor,
            image = coverImage,
            size = BookCoverSize.Medium,
            modifier = Modifier
                .offset(x = spacing.space20, y = -spacing.space16)
                .dropShadow(
                    shape = defaultCoverShape(coverColor, BookCoverSize.Medium),
                    shadow = InklingTheme.shadows.floating,
                ),
        )
    }
}

@Composable
private fun BandDetail(detail: String) {
    Text(
        text = detail.replace(DateSpaces, NO_BREAK_SPACE),
        modifier = Modifier.semantics { text = AnnotatedString(detail) },
        color = InklingTheme.colors.text.inverseSecondary,
        style = InklingTheme.typography.captionMd.breakingAtSpaces(),
    )
}

// "2026년 11월 12일" 안의 띄어쓰기에서는 줄을 바꾸지 않는다.
private val DateSpaces = Regex("""(?<=\d[년월]) (?=\d)""")
private const val NO_BREAK_SPACE = "\u00A0"
private val ForwardIconSize = 20.dp
