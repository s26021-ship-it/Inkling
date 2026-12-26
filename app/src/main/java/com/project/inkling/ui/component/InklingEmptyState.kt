package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 빈 상태의 버튼 모양. */
enum class EmptyStateActionStyle {
    /** 기록이 아예 없어 버튼이 다음 할 일일 때 */
    Primary,

    /** 검색하거나 거른 결과가 없어 조건을 고치는 것이 먼저일 때 */
    Secondary,
}

/** 아직 내용이 없을 때 이유와 다음에 할 일을 보여 준다. 위치와 스크롤은 화면이 정한다. */
@Composable
fun InklingEmptyState(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    action: InklingButtonAction,
    modifier: Modifier = Modifier,
    actionStyle: EmptyStateActionStyle = EmptyStateActionStyle.Primary,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    Column(
        modifier = modifier
            // 호출부가 fillMaxWidth를 넘겨도 최대 폭을 지키고 가운데에 둔다.
            .wrapContentWidth()
            .widthIn(max = EmptyStateMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(EmptyStateIconBackgroundSize)
                .background(colors.surface.tint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(EmptyStateIconSize),
                tint = colors.text.accent,
            )
        }

        Spacer(Modifier.height(spacing.space20))

        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            color = colors.text.primary,
            style = typography.titleSection.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(spacing.space8))

        Text(
            text = description,
            color = colors.text.secondary,
            style = typography.bodyMd.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(spacing.space24))

        when (actionStyle) {
            EmptyStateActionStyle.Primary -> PrimaryActionButton(action)
            EmptyStateActionStyle.Secondary -> SecondaryActionButton(action)
        }
    }
}

private val EmptyStateMaxWidth = 310.dp
private val EmptyStateIconBackgroundSize = 72.dp
private val EmptyStateIconSize = 32.dp
