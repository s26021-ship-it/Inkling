package com.project.inkling.ui.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 별을 누르거나 밀거나 좌우 방향키로 0.5점 단위로 매기는 별점. [rating]은 0~10이다.
 *
 * 첫 별의 왼쪽 밖으로 밀면 0점이 된다. 폭이 모자라면 별을 줄인다.
 */
@Composable
fun RatingInput(
    rating: Int,
    onRatingChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentRating by rememberUpdatedState(rating)
    val currentOnRatingChange by rememberUpdatedState(onRatingChange)
    val changeRating = { newRating: Int ->
        if (newRating != currentRating) currentOnRatingChange(newRating)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val label = stringResource(R.string.rating_label)
    val description = ratingDescription(rating)
    Row(
        modifier = modifier
            .widthIn(max = RatingInputWidth)
            .fillMaxWidth()
            .reportHeight(LargeStarSize)
            .height(RatingInputTouchHeight)
            .semantics {
                contentDescription = label
                stateDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = rating / 2f,
                    range = 0f..STAR_COUNT.toFloat(),
                    steps = MAX_RATING - 1,
                )
                setProgress { target ->
                    val newRating = (target * 2).roundToInt().coerceIn(0, MAX_RATING)
                    val isChanged = newRating != rating
                    changeRating(newRating)
                    isChanged
                }
            }
            .onKeyEvent { event ->
                val step = when (event.key) {
                    Key.DirectionLeft -> -1
                    Key.DirectionRight -> 1
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) {
                    changeRating((currentRating + step).coerceIn(0, MAX_RATING))
                }
                true
            }
            .focusable(interactionSource = interactionSource)
            .indication(interactionSource, LocalIndication.current)
            .pointerInput(Unit) {
                val gap = StarGap.toPx()
                detectTapGestures { position ->
                    changeRating(ratingAt(position.x, size.width.toFloat(), gap))
                }
            }
            .pointerInput(Unit) {
                val gap = StarGap.toPx()
                // 가로로 민 것만 받아 화면의 세로 스크롤을 막지 않는다.
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    changeRating(ratingAt(change.position.x, size.width.toFloat(), gap))
                }
            },
        horizontalArrangement = Arrangement.spacedBy(StarGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(STAR_COUNT) { index ->
            RatingStar(
                rating = rating,
                index = index,
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f),
            )
        }
    }
}

/** 별 사이 간격은 앞 별의 오른쪽 반으로 본다. */
internal fun ratingAt(x: Float, totalWidth: Float, gap: Float): Int {
    if (x < 0f) return 0
    val starSize = (totalWidth - gap * (STAR_COUNT - 1)) / STAR_COUNT
    val starIndex = floor(x / (starSize + gap)).toInt().coerceAtMost(STAR_COUNT - 1)
    val isLeftHalf = x - starIndex * (starSize + gap) < starSize / 2
    return starIndex * 2 + if (isLeftHalf) 1 else 2
}

private val LargeStarSize = 40.dp
private val StarGap = 10.dp
private val RatingInputWidth = 240.dp
private val RatingInputTouchHeight = 48.dp
