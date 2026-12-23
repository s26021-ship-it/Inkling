package com.project.inkling.ui.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.project.inkling.ui.theme.InklingTheme

/**
 * 화면 아래에 고정하는 버튼 줄. 키보드가 올라오면 그 위에 붙는다.
 *
 * [secondaryAction]이 있으면 왼쪽에 글자 폭으로 두고 [primaryAction]이 나머지를 채운다.
 */
@Composable
fun InklingBottomActionBar(
    primaryAction: InklingButtonAction,
    modifier: Modifier = Modifier,
    secondaryAction: InklingButtonAction? = null,
) {
    val spacing = InklingTheme.spacing
    BottomBarContainer(insets = actionBarInsets(), modifier = modifier) {
        val contentModifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.space20, vertical = spacing.space12)
        if (secondaryAction == null) {
            PrimaryActionButton(primaryAction, contentModifier)
        } else {
            ButtonPair(
                style = ButtonPairStyle.FillEnd,
                start = { SecondaryActionButton(secondaryAction) },
                end = { PrimaryActionButton(primaryAction) },
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun actionBarInsets(): WindowInsets =
    // 낮은 창에서 바까지 키보드 위로 올리면 입력 칸이 보일 자리가 없다.
    if (isShortWindow()) {
        bottomBarInsetsWithoutKeyboard()
    } else {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    }
