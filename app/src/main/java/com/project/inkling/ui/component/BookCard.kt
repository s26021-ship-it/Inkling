package com.project.inkling.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/**
 * 책장 격자의 책 한 권. 폭은 격자 칸이 정한다.
 *
 * @param rating 0~10(0.5점 단위). 0이면 별 대신 [statusLabel]을 보여 준다.
 * @param quoteCount 0이면 문장 수를 숨긴다.
 */
@Composable
fun BookCard(
    title: String,
    author: String,
    coverColor: InklingCoverColor?,
    rating: Int,
    statusLabel: String,
    quoteCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverImage: BookCoverImage? = null,
) {
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(spacing.space12),
    ) {
        CardCover(title = title, author = author, coverColor = coverColor, coverImage = coverImage)
        Column(verticalArrangement = Arrangement.spacedBy(spacing.space4)) {
            Text(
                text = title,
                color = InklingTheme.colors.text.primary,
                style = InklingTheme.typography.labelSmBold,
                maxLines = if (isLargeFontScale()) LARGE_FONT_TITLE_MAX_LINES else 1,
                overflow = TextOverflow.Ellipsis,
            )
            // 한 줄에 들어가지 않으면 문장 수가 다음 줄로 내려간다.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (rating > 0) {
                    CardRating(rating)
                } else {
                    CardCaption(statusLabel, Modifier.padding(end = spacing.space4))
                }
                if (quoteCount > 0) {
                    CardCaption(stringResource(R.string.book_quote_count, quoteCount.toString()))
                }
            }
        }
    }
}

@Composable
private fun CardCover(
    title: String,
    author: String,
    coverColor: InklingCoverColor?,
    coverImage: BookCoverImage?,
) {
    val spineColor = InklingTheme.colors.text.disabled
    BookCover(
        title = title,
        author = author,
        color = coverColor,
        image = coverImage,
        size = BookCoverSize.Large,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(CARD_COVER_RATIO)
            .dropShadow(CardCoverShape, InklingTheme.shadows.floating)
            .drawWithContent {
                drawContent()
                drawRect(
                    color = spineColor,
                    topLeft = Offset(CardSpineX.toPx(), 0f),
                    size = Size(CardSpineWidth.toPx(), size.height),
                    alpha = CARD_SPINE_ALPHA,
                )
            },
        shape = CardCoverShape,
    )
}

@Composable
private fun CardRating(rating: Int) {
    val spacing = InklingTheme.spacing
    val description = ratingDescription(rating)
    Row(
        modifier = Modifier
            .padding(end = spacing.space4)
            .clearAndSetSemantics { text = AnnotatedString(description) },
        horizontalArrangement = Arrangement.spacedBy(spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(InklingIcons.StarFilled),
            contentDescription = null,
            modifier = Modifier.size(CardStarSize),
            tint = Color.Unspecified,
        )
        CardCaption(ratingText(rating))
    }
}

@Composable
private fun CardCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = InklingTheme.colors.text.secondary,
        style = InklingTheme.typography.captionMd.breakingAtSpaces(),
    )
}

private const val LARGE_FONT_TITLE_MAX_LINES = 3
private const val CARD_COVER_RATIO = 104f / 156f
private const val CARD_SPINE_ALPHA = 0.35f
private val CardSpineX = 6.dp
private val CardSpineWidth = 2.dp
private val CardStarSize = 14.dp
private val CardCoverShape = RoundedCornerShape(
    topStart = 3.dp,
    topEnd = 8.dp,
    bottomEnd = 8.dp,
    bottomStart = 3.dp,
)
