@file:OptIn(ExperimentalTextApi::class)

package com.project.inkling.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.text.style.LineHeightStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypeTest {
    private val inklingStyles = textStylesOf(inklingTypography)
    private val materialStyles = textStylesOf(Typography)

    @Test
    fun everyFontSetsWghtAxisToItsWeight() {
        val fontFamilies = listOf(PlayfairDisplayFontFamily, NotoSerifKrFontFamily, NotoSansKrFontFamily)

        fontFamilies.flatMap(::resourceFontsOf).forEach { font ->
            val wghtValues = font.variationSettings.settings
                .filter { it.axisName == "wght" }
                .map { it.toVariationValue(null) }

            assertEquals(listOf(font.weight.weight.toFloat()), wghtValues)
        }
    }

    @Test
    fun everyTextStyleHasFontForItsWeightAndStyle() {
        (inklingStyles + materialStyles).forEach { (name, textStyle) ->
            val matchingFonts = resourceFontsOf(textStyle.fontFamily!!).filter { font ->
                font.weight == textStyle.fontWeight && font.style == textStyle.fontStyle
            }

            assertEquals(name, 1, matchingFonts.size)
        }
    }

    @Test
    fun playfairDisplayProvidesOnlyBoldItalic() {
        val faces = resourceFontsOf(PlayfairDisplayFontFamily).map { it.weight to it.style }

        assertEquals(listOf(FontWeight.Bold to FontStyle.Italic), faces)
    }

    @Test
    fun textStylesFollowFigmaSpec() {
        val figmaStyles = mapOf(
            "logoXl" to FigmaStyle(PlayfairDisplayFontFamily, FontWeight.Bold, size = 60, lineHeight = 72),
            "logoMd" to FigmaStyle(PlayfairDisplayFontFamily, FontWeight.Bold, size = 26, lineHeight = 32),
            "logoSm" to FigmaStyle(PlayfairDisplayFontFamily, FontWeight.Bold, size = 15, lineHeight = 20),
            "quoteHero" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 30, lineHeight = 48),
            "quoteDetail" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 24, lineHeight = 40),
            "quoteHeroLong" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 22, lineHeight = 36),
            "quoteList" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 17, lineHeight = 28),
            "quoteCard" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 20, lineHeight = 36),
            "quoteSmall" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 15, lineHeight = 32),
            "quotePage" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 15, lineHeight = 32),
            "titleScreen" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 28, lineHeight = 40),
            "titleSection" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 20, lineHeight = 28),
            "coverTitle" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 14, lineHeight = 20),
            "coverTitleSm" to FigmaStyle(NotoSerifKrFontFamily, FontWeight.Normal, size = 10, lineHeight = 14),
            "bodyMd" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Normal, size = 15, lineHeight = 24),
            "bodySm" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Normal, size = 14, lineHeight = 20),
            "labelLg" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Bold, size = 16, lineHeight = 24),
            "labelMd" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Bold, size = 15, lineHeight = 24),
            "labelSm" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Medium, size = 14, lineHeight = 20),
            "labelSmBold" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Bold, size = 14, lineHeight = 20),
            "captionMd" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Normal, size = 13, lineHeight = 20),
            "captionSm" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Normal, size = 12, lineHeight = 16),
            "tabDefault" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Medium, size = 11, lineHeight = 16),
            "tabSelected" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Bold, size = 11, lineHeight = 16),
            "numberLg" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Bold, size = 40, lineHeight = 48),
            "numberRating" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Bold, size = 24, lineHeight = 32),
            "numberMd" to FigmaStyle(NotoSansKrFontFamily, FontWeight.Bold, size = 17, lineHeight = 24),
        )

        assertEquals(figmaStyles.keys, inklingStyles.keys)
        figmaStyles.forEach { (name, expected) ->
            val textStyle = inklingStyles.getValue(name)

            assertEquals(name, expected.fontFamily, textStyle.fontFamily)
            assertEquals(name, expected.fontWeight, textStyle.fontWeight)
            assertTrue(name, textStyle.fontSize.isSp)
            assertTrue(name, textStyle.lineHeight.isSp)
            assertEquals(name, expected.size.toFloat(), textStyle.fontSize.value, 0f)
            assertEquals(name, expected.lineHeight.toFloat(), textStyle.lineHeight.value, 0f)
        }
    }

    @Test
    fun everyTextStyleCentersLineHeightWithoutTrim() {
        val expected = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

        (inklingStyles + materialStyles).forEach { (name, textStyle) ->
            assertEquals(name, expected, textStyle.lineHeightStyle)
        }
    }

    // 축을 지정하면 정적 글꼴이 제 굵기로 그려지지 않을 수 있다.
    @Test
    fun staticFontsHaveOnlyRegularWithoutAxes() {
        val fontFamilies = listOf(
            NanumMyeongjoFontFamily,
            GowunBatangFontFamily,
            GowunDodumFontFamily,
            NanumPenFontFamily,
        )

        fontFamilies.forEach { fontFamily ->
            val font = resourceFontsOf(fontFamily).single()

            assertEquals(FontWeight.Normal to FontStyle.Normal, font.weight to font.style)
            assertTrue(font.variationSettings.settings.isEmpty())
            // 글꼴을 읽는 동안 다른 글꼴이 먼저 보이지 않아야 한다.
            assertEquals(FontLoadingStrategy.Blocking, font.loadingStrategy)
        }
    }

    @Test
    fun withQuoteTypeface_changesOnlyFamilyAndSizeOfQuoteStyles() {
        val quoteStyleNames = setOf(
            "quoteHero",
            "quoteDetail",
            "quoteHeroLong",
            "quoteList",
            "quoteCard",
            "quoteSmall",
        )

        val changedStyles = textStylesOf(
            inklingTypography.withQuoteTypeface(
                InklingQuoteTypeface(NanumPenFontFamily, sizeScale = 1.5f),
            ),
        )

        assertEquals(inklingStyles.keys, changedStyles.keys)
        inklingStyles.forEach { (name, original) ->
            val expected = if (name in quoteStyleNames) {
                original.copy(
                    fontFamily = NanumPenFontFamily,
                    fontSize = original.fontSize * 1.5f,
                )
            } else {
                original
            }
            assertEquals(name, expected, changedStyles.getValue(name))
        }
    }

    private fun resourceFontsOf(fontFamily: FontFamily): List<ResourceFont> =
        (fontFamily as FontListFontFamily).fonts.map { it as ResourceFont }

    private fun textStylesOf(typography: Any): Map<String, TextStyle> =
        typography.javaClass.declaredFields
            .filter { it.type == TextStyle::class.java }
            .associate { field ->
                field.isAccessible = true
                field.name to field.get(typography) as TextStyle
            }

    private data class FigmaStyle(
        val fontFamily: FontFamily,
        val fontWeight: FontWeight,
        val size: Int,
        val lineHeight: Int,
    )
}
