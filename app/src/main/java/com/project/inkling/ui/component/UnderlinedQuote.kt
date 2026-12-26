package com.project.inkling.ui.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
 * 줄마다 손그림 밑줄을 그은 책 문장.
 *
 * @param breaksAtSpaces 같은 자리에서 고치는 문장은 입력 칸과 줄 위치가 같도록 false로 둔다.
 * @param underlineProgress 밑줄을 얼마나 그었는지(0~1). 그릴 때마다 읽는다.
 */
@Composable
fun UnderlinedQuote(
    text: String,
    style: UnderlinedQuoteStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    breaksAtSpaces: Boolean = true,
    underlineProgress: () -> Float = { 1f },
) {
    val appearance = underlinedQuoteAppearance(style)
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        modifier = modifier
            .trimFirstLineTop(appearance)
            .drawBehind {
                textLayout?.let { drawQuoteUnderlines(it, appearance, underlineProgress()) }
            },
        color = appearance.textColor,
        style = if (breaksAtSpaces) {
            appearance.textStyle.breakingAtSpaces()
        } else {
            appearance.textStyle
        },
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { textLayout = it },
    )
}

@Immutable
internal data class UnderlinedQuoteAppearance(
    val textStyle: TextStyle,
    val textColor: Color,
    val underlineColor: Color,
    val curve: UnderlineCurve,
    /** 줄 위쪽에서 밑줄까지를 줄 높이로 나눈 비율 */
    val underlinePosition: Float,
    /** 밑줄이 글자보다 양쪽으로 더 나가는 길이 */
    val underlineOverhang: Dp,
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
            underlineColor = colors.decoration.underline,
            curve = WideUnderlineCurve,
            underlinePosition = 42f / 48f,
            underlineOverhang = 1.dp,
        )

        UnderlinedQuoteStyle.OnDark -> UnderlinedQuoteAppearance(
            textStyle = typography.quoteHeroLong,
            textColor = colors.text.inverse,
            underlineColor = colors.text.inverseSecondary,
            curve = WideUnderlineCurve,
            underlinePosition = 31f / 36f,
            underlineOverhang = 1.dp,
        )

        // Figma는 28dp 글 아래에 밑줄 자리 4dp와 줄 간격 4dp를 둔다. 줄 높이를 36으로 합치면
        // 글자가 4씩 내려가므로 첫 줄 위에서 그만큼 덜어 낸다. 두 줄이면 68이 된다.
        UnderlinedQuoteStyle.Card -> UnderlinedQuoteAppearance(
            textStyle = typography.titleSection.copy(lineHeight = CardLineHeight),
            textColor = colors.text.primary,
            underlineColor = colors.border.control,
            curve = CardUnderlineCurve,
            underlinePosition = 32f / 36f,
            underlineOverhang = 0.dp,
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
