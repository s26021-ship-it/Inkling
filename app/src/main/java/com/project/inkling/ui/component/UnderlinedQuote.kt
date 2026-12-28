package com.project.inkling.ui.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.project.inkling.ui.theme.InklingTheme
import kotlin.math.roundToInt

enum class UnderlinedQuoteStyle {
    /** 밝은 바탕의 큰 문장 */
    Hero,

    /** 네이비 바탕의 문장 */
    OnDark,

    /** 문장과 책 카드 안의 문장 */
    Card,
}

/**
 * 밑줄 친 책 문장. 이름과 달리 밑줄은 그리지 않는다.
 *
 * @param breaksAtSpaces 같은 자리에서 고치는 문장은 입력 칸과 줄 위치가 같도록 false로 둔다.
 */
@Composable
fun UnderlinedQuote(
    text: String,
    style: UnderlinedQuoteStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    breaksAtSpaces: Boolean = true,
) {
    val appearance = underlinedQuoteAppearance(style)
    Text(
        text = text,
        modifier = modifier.trimFirstLineTop(appearance),
        color = appearance.textColor,
        style = if (breaksAtSpaces) {
            appearance.textStyle.breakingAtSpaces()
        } else {
            appearance.textStyle
        },
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Immutable
internal data class UnderlinedQuoteAppearance(
    val textStyle: TextStyle,
    val textColor: Color,
    /** 첫 줄 위에서 덜어 낼 높이를 줄 높이로 나눈 비율 */
    val firstLineTrim: Float = 0f,
)

@Composable
internal fun underlinedQuoteAppearance(style: UnderlinedQuoteStyle): UnderlinedQuoteAppearance {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    return when (style) {
        UnderlinedQuoteStyle.Hero -> UnderlinedQuoteAppearance(
            textStyle = typography.quoteHero,
            textColor = colors.text.primary,
        )

        UnderlinedQuoteStyle.OnDark -> UnderlinedQuoteAppearance(
            textStyle = typography.quoteHeroLong,
            textColor = colors.text.inverse,
        )

        // 28dp 글의 줄 사이를 8dp 벌리려고 줄 높이를 36으로 둔다. 글자가 4씩 내려가므로 첫 줄 위에서
        // 그만큼 덜어 낸다. 두 줄이면 68이 된다.
        UnderlinedQuoteStyle.Card -> UnderlinedQuoteAppearance(
            textStyle = typography.titleSection.copy(lineHeight = CardLineHeight),
            textColor = colors.text.primary,
            firstLineTrim = 4f / 36f,
        )
    }
}

/** 첫 줄 위의 남는 높이만큼 글을 올리고 전체 높이도 그만큼 줄인다. */
internal fun Modifier.trimFirstLineTop(
    appearance: UnderlinedQuoteAppearance,
): Modifier = layout { measurable, constraints ->
    val trimmedHeight = (textLineHeightPx(appearance.textStyle) * appearance.firstLineTrim)
        .roundToInt()
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    layout(placeable.width, (placeable.height - trimmedHeight).coerceAtLeast(0)) {
        placeable.place(0, -trimmedHeight)
    }
}

private val CardLineHeight = 36.sp
