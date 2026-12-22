package com.project.inkling.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// 원시 색(Figma "디자인 토큰"). 화면은 InklingTheme.colors의 용도별 이름만 쓴다.
internal val Navy900 = Color(0xFF121A2E)
internal val Navy700 = Color(0xFF1F2A44)
internal val Navy500 = Color(0xFF3D4F78)
internal val Navy300 = Color(0xFF8E9BB8)
internal val Navy200 = Color(0xFFCCD2DF)
internal val Navy100 = Color(0xFFDCE1EC)
internal val Navy50 = Color(0xFFEEF0F5)
internal val Paper = Color(0xFFFBFAF7)
internal val White = Color(0xFFFFFFFF)
internal val Ink = Color(0xFF151B2B)
internal val SubText = Color(0xFF5B6378)
internal val Line = Color(0xFFE4E1D8)
internal val LineCool = Color(0xFFE1E5ED)

// Figma 문서가 "근사값"으로 표시한 색
internal val PageApprox = Color(0xFFF3EFEA)
internal val HighlightApprox = Color(0xFFC1C2C8)
internal val ViewfinderApprox = Color(0xFF2C3652)
internal val CoverIvoryApprox = Color(0xFFE7E1D3)
internal val CoverRedApprox = Color(0xFF71332D)
internal val CoverGreenApprox = Color(0xFF44594D)
internal val CoverGrayApprox = Color(0xFFF3F1EC)
internal val CoverTanApprox = Color(0xFFC5B38F)

@Immutable
data class InklingColors(
    val bg: InklingBackgroundColors = InklingBackgroundColors(),
    val surface: InklingSurfaceColors = InklingSurfaceColors(),
    val text: InklingTextColors = InklingTextColors(),
    val border: InklingBorderColors = InklingBorderColors(),
    val action: InklingActionColors = InklingActionColors(),
    val rating: InklingRatingColors = InklingRatingColors(),
    val decoration: InklingDecorationColors = InklingDecorationColors(),
    val card: InklingCardColors = InklingCardColors(),
)

@Immutable
data class InklingBackgroundColors(
    val page: Color = White,
    val brand: Color = Navy700,
    val camera: Color = Navy900,
    val viewfinder: Color = ViewfinderApprox,
    val wallpaper: Color = Navy100,
)

@Immutable
data class InklingSurfaceColors(
    val card: Color = White,
    val tint: Color = Navy50,
    val bookPage: Color = Navy50,
    val highlight: Color = Navy200,
    val selected: Color = Navy100,
    val coverPlaceholder: Color = Navy50,
    val onDark: Color = Navy700,
)

@Immutable
data class InklingTextColors(
    val primary: Color = Ink,
    val secondary: Color = SubText,
    val accent: Color = Navy500,
    val brand: Color = Navy700,
    // 장식 아이콘 전용. 대비가 낮아 정보를 담은 글자에는 쓰지 않는다.
    val disabled: Color = Navy300,
    val inverse: Color = White,
    val inverseSecondary: Color = Navy300,
)

@Immutable
data class InklingBorderColors(
    val default: Color = LineCool,
    val strong: Color = Navy700,
    val control: Color = Navy300,
    val coverPlaceholder: Color = Navy100,
)

@Immutable
data class InklingActionColors(
    val primary: Color = Navy700,
    val pressed: Color = Navy900,
    val disabled: Color = Navy100,
    val danger: Color = CoverRedApprox,
)

@Immutable
data class InklingRatingColors(
    val on: Color = Navy700,
    val off: Color = Navy300,
)

@Immutable
data class InklingDecorationColors(
    val underline: Color = Navy500,
)

/** 공유 카드 배경과 그 위에서 4.5:1 이상 대비가 나는 글자색. */
@Immutable
data class InklingCardColor(
    val background: Color,
    val content: Color,
)

@Immutable
data class InklingCardColors(
    val navy: InklingCardColor = InklingCardColor(Navy700, White),
    val blue: InklingCardColor = InklingCardColor(Navy500, White),
    val blueGray: InklingCardColor = InklingCardColor(Navy300, Ink),
    val mist: InklingCardColor = InklingCardColor(Navy100, Ink),
    val white: InklingCardColor = InklingCardColor(White, Ink),
    // Figma 화면만으로는 cover-gray와 page 중 어느 쪽인지 구분되지 않아 page를 쓴다(확인 필요).
    val paper: InklingCardColor = InklingCardColor(PageApprox, Ink),
    val ivory: InklingCardColor = InklingCardColor(CoverIvoryApprox, Ink),
    val tan: InklingCardColor = InklingCardColor(CoverTanApprox, Ink),
    val green: InklingCardColor = InklingCardColor(CoverGreenApprox, White),
    val red: InklingCardColor = InklingCardColor(CoverRedApprox, White),
    val night: InklingCardColor = InklingCardColor(Navy900, White),
)
