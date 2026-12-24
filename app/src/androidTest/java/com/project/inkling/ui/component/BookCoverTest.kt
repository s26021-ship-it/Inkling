package com.project.inkling.ui.component

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.project.inkling.ui.theme.InklingColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BookCoverTest {
    @get:Rule
    val rule = createComposeRule()

    private val colors = InklingColors()

    @Test
    fun missingColor_showsImageIconInsteadOfTitle() {
        rule.setContent {
            SizedContent(350.dp) {
                Column {
                    BookCover(
                        title = "데미안",
                        author = "헤르만 헤세",
                        color = null,
                        size = BookCoverSize.Medium,
                        modifier = Modifier.testTag("gray"),
                    )
                    BookCover(
                        title = "데미안",
                        author = "헤르만 헤세",
                        color = colors.cover.navy,
                        size = BookCoverSize.Medium,
                        modifier = Modifier.testTag("navy"),
                    )
                }
            }
        }
        val gray = capture("gray").pixels()
        val navy = capture("navy").pixels()

        assertTrue(colors.surface.coverPlaceholder.toArgb() in gray)
        assertTrue(colors.text.accent.toArgb() in gray)
        assertTrue(colors.cover.navy.background.toArgb() in navy)
        assertFalse(colors.surface.coverPlaceholder.toArgb() in navy)
    }

    @Test
    fun preview_withoutColor_keepsSizeAndShowsPlaceholder() {
        rule.setContent {
            SizedContent(350.dp) {
                BookCoverPreview("데미안", "", color = null, Modifier.testTag("preview"))
            }
        }

        val bounds = rule.onNodeWithTag("preview").getUnclippedBoundsInRoot()
        assertEquals(132.5f, bounds.width.value, 1f)
        assertEquals(198.75f, bounds.height.value, 1f)
        val pixels = capture("preview").pixels()
        assertTrue(colors.surface.coverPlaceholder.toArgb() in pixels)
        assertTrue(colors.text.disabled.toArgb() in pixels)
    }

    @Test
    fun colorCover_looksTheSameAtLargeFont() {
        var fontScale by mutableFloatStateOf(1f)
        rule.setContent {
            SizedContent(350.dp, fontScale) {
                BookCover(
                    title = "데미안",
                    author = "헤르만 헤세",
                    color = colors.cover.navy,
                    size = BookCoverSize.Large,
                    modifier = Modifier.testTag("cover"),
                )
            }
        }
        val before = capture("cover")

        rule.runOnIdle { fontScale = 2f }

        assertTrue(before.sameAs(capture("cover")))
    }

    @Test
    fun coverText_isNotReadAloud() {
        rule.setContent {
            SizedContent(350.dp) {
                Column {
                    BookCover("데미안", "헤르만 헤세", colors.cover.navy, BookCoverSize.Large)
                    BookCover("데미안", "헤르만 헤세", null, BookCoverSize.Large)
                }
            }
        }

        listOf("데미안", "헤르만 헤세").forEach { text ->
            rule.onNodeWithText(text).assertDoesNotExist()
        }
    }

    @Test
    fun bookRow_readsTitleOnce() {
        rule.setContent {
            SizedContent(350.dp) {
                BookRow("데미안", "헤르만 헤세", colors.cover.navy, BookRowState.OnShelf {})
            }
        }

        val texts = rule.onNodeWithText("데미안")
            .fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
        assertEquals(listOf("데미안", "헤르만 헤세", "책장에 있음"), texts)
    }

    private fun capture(tag: String): Bitmap =
        rule.onNodeWithTag(tag).captureToImage().asAndroidBitmap()

    private fun Bitmap.pixels(): Set<Int> = IntArray(width * height)
        .also { getPixels(it, 0, width, 0, 0, width, height) }
        .toSet()
}
