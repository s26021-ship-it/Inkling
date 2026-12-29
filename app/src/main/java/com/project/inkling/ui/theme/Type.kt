package com.project.inkling.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.project.inkling.R

internal val PlayfairDisplayFontFamily = FontFamily(
    variableFont(R.font.playfair_display_italic, FontWeight.Bold, FontStyle.Italic),
)

internal val NotoSerifKrFontFamily = FontFamily(
    variableFont(R.font.noto_serif_kr, FontWeight.Normal),
)

internal val NotoSansKrFontFamily = FontFamily(
    variableFont(R.font.noto_sans_kr, FontWeight.Normal),
    variableFont(R.font.noto_sans_kr, FontWeight.Medium),
    variableFont(R.font.noto_sans_kr, FontWeight.Bold),
)

internal val NanumMyeongjoFontFamily = regularFontFamily(R.font.nanum_myeongjo)
internal val GowunBatangFontFamily = regularFontFamily(R.font.gowun_batang)
internal val GowunDodumFontFamily = regularFontFamily(R.font.gowun_dodum)
internal val NanumPenFontFamily = regularFontFamily(R.font.nanum_pen_script)

// 손글씨는 같은 크기에서 다른 글꼴보다 작아 보인다.
internal const val NANUM_PEN_SIZE_SCALE = 1.4f

// 굵기가 하나뿐인 정적 글꼴이라 축을 지정하지 않는다.
private fun regularFontFamily(resId: Int) = FontFamily(Font(resId, FontWeight.Normal))

// 가변 글꼴은 wght 축을 지정하지 않으면 기본 인스턴스(Noto Serif KR 200, Noto Sans KR 100)로 그려질 수 있다.
@OptIn(ExperimentalTextApi::class)
private fun variableFont(
    resId: Int,
    weight: FontWeight,
    style: FontStyle = FontStyle.Normal,
) = Font(
    resId = resId,
    weight = weight,
    style = style,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

@Immutable
data class InklingTypography(
    val logoXl: TextStyle = logoStyle(fontSize = 60, lineHeight = 72),
    val logoMd: TextStyle = logoStyle(fontSize = 26, lineHeight = 32),
    val logoSm: TextStyle = logoStyle(fontSize = 15, lineHeight = 20),
    val quoteHero: TextStyle = serifStyle(fontSize = 30, lineHeight = 48),
    val quoteDetail: TextStyle = serifStyle(fontSize = 24, lineHeight = 40),
    val quoteHeroLong: TextStyle = serifStyle(fontSize = 22, lineHeight = 36),
    val quoteList: TextStyle = serifStyle(fontSize = 17, lineHeight = 28),
    val quoteCard: TextStyle = serifStyle(fontSize = 20, lineHeight = 36),
    val quoteSmall: TextStyle = serifStyle(fontSize = 15, lineHeight = 32),
    /** 촬영한 책 페이지. 고른 문장 글꼴을 따르지 않는다. */
    val quotePage: TextStyle = serifStyle(fontSize = 15, lineHeight = 32),
    val titleScreen: TextStyle = serifStyle(fontSize = 28, lineHeight = 40),
    val titleSection: TextStyle = serifStyle(fontSize = 20, lineHeight = 28),
    val coverTitle: TextStyle = serifStyle(fontSize = 14, lineHeight = 20),
    val coverTitleSm: TextStyle = serifStyle(fontSize = 10, lineHeight = 14),
    val bodyMd: TextStyle = sansStyle(FontWeight.Normal, fontSize = 15, lineHeight = 24),
    val bodySm: TextStyle = sansStyle(FontWeight.Normal, fontSize = 14, lineHeight = 20),
    val labelLg: TextStyle = sansStyle(FontWeight.Bold, fontSize = 16, lineHeight = 24),
    val labelMd: TextStyle = sansStyle(FontWeight.Bold, fontSize = 15, lineHeight = 24),
    val labelSm: TextStyle = sansStyle(FontWeight.Medium, fontSize = 14, lineHeight = 20),
    val labelSmBold: TextStyle = sansStyle(FontWeight.Bold, fontSize = 14, lineHeight = 20),
    val captionMd: TextStyle = sansStyle(FontWeight.Normal, fontSize = 13, lineHeight = 20),
    val captionSm: TextStyle = sansStyle(FontWeight.Normal, fontSize = 12, lineHeight = 16),
    val tabDefault: TextStyle = sansStyle(FontWeight.Medium, fontSize = 11, lineHeight = 16),
    val tabSelected: TextStyle = sansStyle(FontWeight.Bold, fontSize = 11, lineHeight = 16),
    val numberLg: TextStyle = sansStyle(FontWeight.Bold, fontSize = 40, lineHeight = 48),
    val numberRating: TextStyle = sansStyle(FontWeight.Bold, fontSize = 24, lineHeight = 32),
    val numberMd: TextStyle = sansStyle(FontWeight.Bold, fontSize = 17, lineHeight = 24),
)

/**
 * 책 문장에 쓰는 글꼴.
 *
 * @property sizeScale 글자가 작아 보이는 글꼴을 키우는 배율. 줄 높이는 바꾸지 않는다.
 */
@Immutable
internal data class InklingQuoteTypeface(
    val fontFamily: FontFamily,
    val sizeScale: Float = 1f,
)

/** 책 문장 스타일의 글꼴과 글자 크기만 바꾼다. */
internal fun InklingTypography.withQuoteTypeface(
    typeface: InklingQuoteTypeface,
): InklingTypography {
    fun TextStyle.inTypeface() = copy(
        fontFamily = typeface.fontFamily,
        fontSize = fontSize * typeface.sizeScale,
    )
    return copy(
        quoteHero = quoteHero.inTypeface(),
        quoteDetail = quoteDetail.inTypeface(),
        quoteHeroLong = quoteHeroLong.inTypeface(),
        quoteList = quoteList.inTypeface(),
        quoteCard = quoteCard.inTypeface(),
        quoteSmall = quoteSmall.inTypeface(),
    )
}

private fun logoStyle(fontSize: Int, lineHeight: Int) =
    inklingTextStyle(PlayfairDisplayFontFamily, FontWeight.Bold, fontSize, lineHeight, FontStyle.Italic)

private fun serifStyle(fontSize: Int, lineHeight: Int) =
    inklingTextStyle(NotoSerifKrFontFamily, FontWeight.Normal, fontSize, lineHeight)

private fun sansStyle(fontWeight: FontWeight, fontSize: Int, lineHeight: Int) =
    inklingTextStyle(NotoSansKrFontFamily, fontWeight, fontSize, lineHeight)

private fun inklingTextStyle(
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    fontSize: Int,
    lineHeight: Int,
    fontStyle: FontStyle = FontStyle.Normal,
) = TextStyle(
    fontFamily = fontFamily,
    fontWeight = fontWeight,
    fontStyle = fontStyle,
    fontSize = fontSize.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

internal val inklingTypography = InklingTypography()

// Material 컴포넌트가 읽는 15개 슬롯도 모두 번들 글꼴을 쓰도록 채운다.
internal val Typography: Typography = Typography(
    displayLarge = inklingTypography.quoteHero,
    displayMedium = inklingTypography.titleScreen,
    displaySmall = inklingTypography.quoteDetail,
    headlineLarge = inklingTypography.titleScreen,
    headlineMedium = inklingTypography.quoteDetail,
    headlineSmall = inklingTypography.titleSection,
    titleLarge = inklingTypography.titleSection,
    titleMedium = inklingTypography.labelLg,
    titleSmall = inklingTypography.labelSmBold,
    bodyLarge = inklingTypography.bodyMd,
    bodyMedium = inklingTypography.bodySm,
    bodySmall = inklingTypography.captionSm,
    labelLarge = inklingTypography.labelSmBold,
    labelMedium = inklingTypography.captionSm,
    labelSmall = inklingTypography.tabDefault,
)
