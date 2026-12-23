package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.project.inkling.ui.theme.InklingTheme

/** 하단 바의 구분선과 배경. 배경은 [insets]까지 채우고 내용은 그 안쪽의 최대 폭에 둔다. */
@Composable
internal fun BottomBarContainer(
    insets: WindowInsets,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.background(InklingTheme.colors.bg.page)) {
        InklingDivider()
        Box(
            modifier = Modifier
                .windowInsetsPadding(insets)
                .inklingContentWidth(),
        ) {
            content()
        }
    }
}
