package com.project.inkling.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingMotion
import com.project.inkling.ui.theme.InklingTheme

/** 접고 펼치는 책 소개와 서지 정보. 값이 없는 줄은 숨긴다. 펼침 상태는 화면이 가진다. */
@Composable
fun BookInfoSection(
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    publisher: String? = null,
    publishYear: Int? = null,
    pageCount: Int? = null,
    isbn: String? = null,
) {
    val spacing = InklingTheme.spacing
    val details = listOfNotNull(
        publisher?.let { R.string.book_info_publisher to it },
        publishYear?.let {
            R.string.book_info_publish_year to
                stringResource(R.string.book_info_publish_year_value, it.toString())
        },
        pageCount?.let {
            R.string.book_info_page_count to
                stringResource(R.string.book_info_page_count_value, it.toString())
        },
        isbn?.let { R.string.book_info_isbn to it },
    ).filter { (_, detail) -> detail.isNotBlank() }

    Column(modifier = modifier.fillMaxWidth()) {
        BookInfoHeader(isExpanded = isExpanded, onExpandedChange = onExpandedChange)
        AnimatedVisibility(
            visible = isExpanded,
            // 접히는 동안 남아 있는 글을 화면 읽기가 읽지 않게 한다.
            modifier = if (isExpanded) Modifier else Modifier.clearAndSetSemantics {},
            enter = expandVertically(bookInfoMotion(isExpanding = true), Alignment.Top) +
                fadeIn(bookInfoMotion(isExpanding = true)),
            exit = shrinkVertically(bookInfoMotion(isExpanding = false), Alignment.Top) +
                fadeOut(bookInfoMotion(isExpanding = false)),
        ) {
            Column(Modifier.padding(top = spacing.space4, bottom = spacing.space16)) {
                if (!description.isNullOrBlank()) {
                    val textStyle = InklingTheme.typography.bodySm
                    Text(
                        text = description,
                        modifier = Modifier
                            .padding(bottom = if (details.isEmpty()) 0.dp else spacing.space16)
                            .snapToLineHeight(textStyle),
                        color = InklingTheme.colors.text.primary,
                        style = textStyle,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
                    details.forEach { (labelRes, detail) ->
                        BookInfoDetail(label = stringResource(labelRes), detail = detail)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookInfoHeader(isExpanded: Boolean, onExpandedChange: (Boolean) -> Unit) {
    val contentColor = InklingTheme.colors.text.primary
    val state = stringResource(if (isExpanded) R.string.state_expanded else R.string.state_collapsed)
    val iconRotation by animateFloatAsState(
        targetValue = if (isExpanded) HALF_TURN_DEGREES else 0f,
        animationSpec = bookInfoMotion(isExpanded),
        label = "bookInfoIcon",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onExpandedChange(!isExpanded) }
            .semantics { stateDescription = state }
            .heightIn(min = BookInfoHeaderMinHeight),
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.book_info),
            modifier = Modifier.weight(1f),
            color = contentColor,
            style = InklingTheme.typography.labelMd.breakingAtSpaces(),
        )
        Icon(
            painter = painterResource(InklingIcons.Down),
            contentDescription = null,
            modifier = Modifier
                .size(BookInfoIconSize)
                .graphicsLayer { rotationZ = iconRotation },
            tint = contentColor,
        )
    }
}

@Composable
private fun BookInfoDetail(label: String, detail: String) {
    val textStyle = InklingTheme.typography.bodySm
    Row(Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = label,
            modifier = Modifier
                .widthIn(min = BookInfoLabelMinWidth)
                .padding(end = InklingTheme.spacing.space8)
                .snapToLineHeight(textStyle),
            color = InklingTheme.colors.text.secondary,
            style = textStyle.breakingAtSpaces(),
        )
        Text(
            text = detail,
            modifier = Modifier
                .weight(1f)
                .snapToLineHeight(textStyle),
            color = InklingTheme.colors.text.primary,
            style = textStyle,
        )
    }
}

private fun <T> bookInfoMotion(isExpanding: Boolean): FiniteAnimationSpec<T> = tween(
    durationMillis = if (isExpanding) InklingMotion.MEDIUM else InklingMotion.SHORT,
    easing = InklingMotion.standard,
)

private const val HALF_TURN_DEGREES = 180f
private val BookInfoHeaderMinHeight = 48.dp
private val BookInfoLabelMinWidth = 88.dp
private val BookInfoIconSize = 20.dp
