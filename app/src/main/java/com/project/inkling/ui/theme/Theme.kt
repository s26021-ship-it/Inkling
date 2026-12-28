package com.project.inkling.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

internal val InklingColorScheme = with(InklingColors()) {
    lightColorScheme(
        primary = action.primary,
        onPrimary = text.inverse,
        primaryContainer = surface.selected,
        onPrimaryContainer = Navy900,
        inversePrimary = Navy300,
        secondary = text.accent,
        onSecondary = text.inverse,
        secondaryContainer = surface.tint,
        onSecondaryContainer = text.brand,
        tertiary = text.accent,
        onTertiary = text.inverse,
        tertiaryContainer = surface.selected,
        onTertiaryContainer = Navy900,
        background = bg.page,
        onBackground = text.primary,
        surface = surface.card,
        onSurface = text.primary,
        surfaceVariant = surface.tint,
        onSurfaceVariant = text.secondary,
        // 표면과 같은 색을 써서 Material의 tonal elevation 색조를 끈다.
        surfaceTint = surface.card,
        inverseSurface = surface.onDark,
        inverseOnSurface = text.inverse,
        error = action.danger,
        onError = text.inverse,
        // Figma에 대응값이 없는 임시 매핑
        errorContainer = CoverIvoryApprox,
        onErrorContainer = action.danger,
        outline = border.control,
        outlineVariant = border.default,
        scrim = Navy900,
        surfaceBright = surface.card,
        surfaceDim = surface.tint,
        surfaceContainerLowest = surface.card,
        surfaceContainerLow = surface.card,
        surfaceContainer = surface.card,
        surfaceContainerHigh = surface.tint,
        surfaceContainerHighest = surface.tint,
        primaryFixed = Navy100,
        primaryFixedDim = Navy300,
        onPrimaryFixed = Navy900,
        onPrimaryFixedVariant = Navy700,
        secondaryFixed = Navy50,
        secondaryFixedDim = Navy200,
        onSecondaryFixed = Navy900,
        onSecondaryFixedVariant = Navy700,
        tertiaryFixed = Navy100,
        tertiaryFixedDim = Navy300,
        onTertiaryFixed = Navy900,
        onTertiaryFixedVariant = Navy700,
    )
}

private val LocalInklingColors = staticCompositionLocalOf { InklingColors() }
private val LocalInklingTypography = staticCompositionLocalOf { inklingTypography }
private val LocalInklingSpacing = staticCompositionLocalOf { InklingSpacing() }
private val LocalInklingShapes = staticCompositionLocalOf { InklingShapes() }
private val LocalInklingShadows = staticCompositionLocalOf { InklingShadows() }

/** 라이트 테마 고정. 시스템 다크 모드와 동적 색상을 따르지 않는다. */
@Composable
fun InklingTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalInklingColors provides InklingColors(),
        LocalInklingTypography provides inklingTypography,
        LocalInklingSpacing provides InklingSpacing(),
        LocalInklingShapes provides InklingShapes(),
        LocalInklingShadows provides InklingShadows(),
    ) {
        MaterialTheme(
            colorScheme = InklingColorScheme,
            shapes = InklingMaterialShapes,
            typography = Typography,
            content = content,
        )
    }
}

/** [content]의 책 문장을 [typeface]로 보인다. [InklingTheme] 안에서 쓴다. */
@Composable
internal fun InklingQuoteTheme(
    typeface: InklingQuoteTypeface,
    content: @Composable () -> Unit,
) {
    val typography = remember(typeface) { inklingTypography.withQuoteTypeface(typeface) }
    CompositionLocalProvider(LocalInklingTypography provides typography, content = content)
}

object InklingTheme {
    val colors: InklingColors
        @Composable
        @ReadOnlyComposable
        get() = LocalInklingColors.current

    val typography: InklingTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalInklingTypography.current

    val spacing: InklingSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalInklingSpacing.current

    val shapes: InklingShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalInklingShapes.current

    val shadows: InklingShadows
        @Composable
        @ReadOnlyComposable
        get() = LocalInklingShadows.current
}
