package com.project.inkling.ui.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.project.inkling.ui.theme.InklingColors
import com.project.inkling.ui.theme.readableContentColorOn

/** 공유 카드 배경에 맞춘 색. [accent]는 따옴표, 밑줄, 안쪽 테두리 선에 쓴다. */
@Immutable
internal data class ShareCardColors(
    val content: Color,
    val accent: Color,
    val source: Color,
)

/** 팔레트에 없는 배경은 사용자가 직접 고른 색이므로 읽기 쉬운 한 가지 색으로 모두 칠한다. */
internal fun shareCardColorsOn(background: Color, colors: InklingColors): ShareCardColors {
    val text = colors.text
    return with(colors.card) {
        when (background) {
            paper.background, white.background, mist.background, ivory.background ->
                ShareCardColors(text.primary, text.disabled, text.secondary)

            navy.background, night.background ->
                ShareCardColors(text.inverse, text.inverse, text.inverseSecondary)

            else -> readableContentColorOn(background).let { ShareCardColors(it, it, it) }
        }
    }
}
