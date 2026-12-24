package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 담은 순서를 나타내는 번호 원. 글꼴 배율에 맞춰 원도 함께 커진다. */
@Composable
fun NumberBadge(number: Int, modifier: Modifier = Modifier) {
    val textStyle = InklingTheme.typography.tabSelected
    val badgeSize = with(LocalDensity.current) { textStyle.fontSize.toDp() * BADGE_TO_TEXT_RATIO }
    Box(
        modifier = modifier
            .height(badgeSize)
            .widthIn(min = badgeSize)
            .background(InklingTheme.colors.action.primary, InklingTheme.shapes.full)
            .padding(horizontal = BadgeHorizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = number.toString(),
            color = InklingTheme.colors.text.inverse,
            style = textStyle,
            maxLines = 1,
        )
    }
}

// 11sp 숫자에 22dp 원
private const val BADGE_TO_TEXT_RATIO = 2
private val BadgeHorizontalPadding = 2.dp
