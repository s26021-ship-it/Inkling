package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 별점을 보여 주기만 하는 별 다섯 개. [rating]은 0~10(0.5점 단위)이다. */
@Composable
fun RatingStars(rating: Int, modifier: Modifier = Modifier) {
    val description = ratingDescription(rating)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
    ) {
        repeat(STAR_COUNT) { index ->
            RatingStar(rating = rating, index = index, modifier = Modifier.size(SmallStarSize))
        }
    }
}

@Composable
internal fun RatingStar(rating: Int, index: Int, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(
            when {
                rating >= (index + 1) * 2 -> InklingIcons.StarFilled
                rating == index * 2 + 1 -> InklingIcons.StarHalf
                else -> InklingIcons.StarEmpty
            },
        ),
        contentDescription = null,
        modifier = modifier,
        tint = Color.Unspecified,
    )
}

@Composable
internal fun ratingDescription(rating: Int): String =
    stringResource(R.string.rating_description, ratingText(rating))

/** 0~10의 별점을 "4.5"처럼 쓴다. */
internal fun ratingText(rating: Int): String = "${rating / 2}.${if (rating % 2 == 0) 0 else 5}"

internal const val STAR_COUNT = 5
internal const val MAX_RATING = STAR_COUNT * 2
private val SmallStarSize = 16.dp
