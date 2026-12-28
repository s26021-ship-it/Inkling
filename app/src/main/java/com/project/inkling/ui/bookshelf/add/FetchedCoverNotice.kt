package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.InklingTextButton
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.component.reportHeight
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.component.textLineHeightPx
import com.project.inkling.ui.theme.InklingTheme

/** 검색으로 채운 표지의 출처(없으면 없다는 안내)와, 색 표지로 바꾸는 버튼. */
@Composable
internal fun FetchedCoverNotice(
    hasImage: Boolean,
    onUseColorClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    val captionStyle = InklingTheme.typography.captionMd.breakingAtSpaces()
    val buttonStyle = InklingTheme.typography.labelSm
    val lineHeight = with(LocalDensity.current) { textLineHeightPx(buttonStyle).toDp() }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(spacing.space8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                if (hasImage) {
                    R.string.book_add_fetched_cover
                } else {
                    R.string.book_add_no_library_cover
                },
            ),
            modifier = Modifier.snapToLineHeight(captionStyle),
            color = InklingTheme.colors.text.secondary,
            style = captionStyle,
        )
        InklingTextButton(
            text = stringResource(R.string.book_add_use_color_cover),
            onClick = onUseColorClick,
            // 누르는 영역은 남기고 줄 높이만 글에 맞춘다. 큰 글꼴에서는 버튼 높이를 그대로 둔다.
            modifier = if (isLargeFontScale()) Modifier else Modifier.reportHeight(lineHeight),
        )
    }
}
