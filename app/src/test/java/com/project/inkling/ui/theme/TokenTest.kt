package com.project.inkling.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenTest {
    private val colors = InklingColors()

    @Test
    fun semanticColorsFollowFigmaSpec() {
        val expected: List<Pair<Color, Long>> = with(colors) {
            listOf(
                bg.page to 0xFFFFFFFF,
                bg.brand to 0xFF1F2A44,
                bg.camera to 0xFF121A2E,
                bg.viewfinder to 0xFF2C3652,
                bg.wallpaper to 0xFFDCE1EC,
                surface.card to 0xFFFFFFFF,
                surface.tint to 0xFFEEF0F5,
                surface.bookPage to 0xFFEEF0F5,
                surface.highlight to 0xFFCCD2DF,
                surface.selected to 0xFFDCE1EC,
                surface.coverPlaceholder to 0xFFEEF0F5,
                surface.onDark to 0xFF1F2A44,
                text.primary to 0xFF151B2B,
                text.secondary to 0xFF5B6378,
                text.accent to 0xFF3D4F78,
                text.brand to 0xFF1F2A44,
                text.disabled to 0xFF8E9BB8,
                text.inverse to 0xFFFFFFFF,
                text.inverseSecondary to 0xFF8E9BB8,
                border.default to 0xFFE1E5ED,
                border.strong to 0xFF1F2A44,
                border.control to 0xFF8E9BB8,
                border.coverPlaceholder to 0xFFDCE1EC,
                action.primary to 0xFF1F2A44,
                action.pressed to 0xFF121A2E,
                action.disabled to 0xFFDCE1EC,
                action.danger to 0xFF71332D,
                rating.on to 0xFF1F2A44,
                rating.off to 0xFF8E9BB8,
                decoration.underline to 0xFF3D4F78,
            )
        }

        expected.forEachIndexed { index, (actual, argb) ->
            assertEquals("index $index", Color(argb), actual)
        }
    }

    @Test
    fun shareCardBackgroundsFollowFigmaSpec() {
        val expected = listOf(
            0xFF1F2A44,
            0xFF3D4F78,
            0xFF8E9BB8,
            0xFFDCE1EC,
            0xFFFFFFFF,
            0xFFF3EFEA,
            0xFFE7E1D3,
            0xFFC5B38F,
            0xFF44594D,
            0xFF71332D,
            0xFF121A2E,
        ).map { Color(it) }

        assertEquals(expected, shareCards().map { it.background })
    }

    @Test
    fun shareCardContentHasReadableContrast() {
        shareCards().forEach { card ->
            val ratio = contrastRatio(card.content, card.background)

            assertTrue("${card.background} 대비 $ratio", ratio >= 4.5f)
        }
    }

    @Test
    fun spacingFollowsFigmaScale() {
        val spacing = with(InklingSpacing()) {
            listOf(space4, space8, space12, space16, space20, space24, space32, space40, space48)
        }

        assertEquals(listOf(4, 8, 12, 16, 20, 24, 32, 40, 48).map { it.dp }, spacing)
    }

    @Test
    fun cornerShapesFollowFigmaScale() {
        val shapes = InklingShapes()

        assertEquals(
            listOf(2, 4, 8, 12, 16, 24).map { RoundedCornerShape(it.dp) },
            with(shapes) { listOf(cover, xs, sm, md, lg, xl) },
        )
        assertEquals(CircleShape, shapes.full)
    }

    @Test
    fun materialColorSchemeUsesOnlyInklingPalette() {
        val palette = listOf(
            0xFF121A2E,
            0xFF1F2A44,
            0xFF3D4F78,
            0xFF8E9BB8,
            0xFFCCD2DF,
            0xFFDCE1EC,
            0xFFEEF0F5,
            0xFFFFFFFF,
            0xFF151B2B,
            0xFF5B6378,
            0xFFE1E5ED,
            0xFFE7E1D3,
            0xFF71332D,
        ).map { Color(it) }.toSet()

        val slots = InklingColorScheme.javaClass.declaredFields
            .filter { it.type == Long::class.javaPrimitiveType }
            .associate { field ->
                field.isAccessible = true
                field.name to Color(field.getLong(InklingColorScheme).toULong())
            }

        assertTrue("슬롯 ${slots.size}", slots.size >= 36)
        slots.forEach { (name, color) ->
            assertTrue("$name $color", color in palette)
        }
    }

    @Test
    fun materialShapesUseInklingShapes() {
        val shapes = InklingShapes()

        assertEquals(
            with(shapes) { listOf(xs, sm, md, lg, xl) },
            with(InklingMaterialShapes) { listOf(extraSmall, small, medium, large, extraLarge) },
        )
    }

    private fun shareCards(): List<InklingCardColor> = with(colors.card) {
        listOf(navy, blue, blueGray, mist, white, paper, ivory, tan, green, red, night)
    }

    private fun contrastRatio(first: Color, second: Color): Float {
        val lighter = maxOf(first.luminance(), second.luminance())
        val darker = minOf(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    @Test
    fun motionFollowsDesignSpec() {
        with(InklingMotion) {
            assertEquals(listOf(100, 150, 220, 400), listOf(PRESS, SHORT, MEDIUM, LONG))
            assertEquals(CubicBezierEasing(0.2f, 0f, 0f, 1f), standard)
            assertEquals(CubicBezierEasing(0f, 0f, 0f, 1f), enter)
            assertEquals(CubicBezierEasing(0.3f, 0f, 1f, 1f), exit)
        }
    }
}
