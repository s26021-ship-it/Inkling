package com.project.inkling.ui.component

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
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
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.asImage
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.theme.InklingColors
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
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
    fun onDarkSurface_addsBorderOnlyToColorCoverWithoutOne() {
        rule.setContent {
            SizedContent(350.dp) {
                Column {
                    listOf("navy" to colors.cover.navy, "ivory" to colors.cover.ivory)
                        .forEach { (name, color) ->
                            listOf(false, true).forEach { isOnDarkSurface ->
                                BookCover(
                                    title = "데미안",
                                    author = "헤르만 헤세",
                                    color = color,
                                    size = BookCoverSize.XSmall,
                                    modifier = Modifier.testTag("$name-$isOnDarkSurface"),
                                    isOnDarkSurface = isOnDarkSurface,
                                )
                            }
                        }
                }
            }
        }

        assertFalse(capture("navy-false").sameAs(capture("navy-true")))
        assertTrue(capture("ivory-false").sameAs(capture("ivory-true")))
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

    @Test
    fun pickedColor_isShownInsteadOfTheImage() {
        rule.setContent {
            SizedContent(350.dp) {
                BookCover(
                    title = "데미안",
                    author = "헤르만 헤세",
                    color = colors.cover.navy,
                    size = BookCoverSize.Medium,
                    modifier = Modifier.testTag(COVER),
                    image = BookCoverImage.Stored(FILE_NAME, libraryUrl = null),
                )
            }
        }

        assertTrue(colors.cover.navy.background.toArgb() in capture(COVER).pixels())
        assertFalse(colors.surface.coverPlaceholder.toArgb() in capture(COVER).pixels())
    }

    @Test
    fun missingFileWithoutAddress_showsTheIcon() {
        setImageCover(BookCoverImage.Stored(FILE_NAME, libraryUrl = null))

        waitForColor(colors.text.accent)
        assertTrue(colors.surface.coverPlaceholder.toArgb() in capture(COVER).pixels())
    }

    @Test
    fun missingFile_isReplacedByTheLibraryCover() {
        setImageCover(BookCoverImage.Stored(FILE_NAME, LIBRARY_URL))

        waitForColor(Color.Red)
    }

    @Test
    fun coverBeingReceived_isGrayWithoutTheIcon_andFailureShowsIt() {
        val answer = CompletableDeferred<Unit>()
        setImageCover(
            image = BookCoverImage.Library(LIBRARY_URL),
            loader = coverLoader { request ->
                answer.await()
                ErrorResult(image = null, request = request, throwable = IOException())
            },
        )
        rule.waitForIdle()
        val receiving = capture(COVER).pixels()
        assertTrue(colors.surface.coverPlaceholder.toArgb() in receiving)
        assertFalse(colors.text.accent.toArgb() in receiving)

        answer.complete(Unit)

        waitForColor(colors.text.accent)
    }

    @Test
    fun coverStays_whileTheSavedFileIsRead() {
        var image by mutableStateOf<BookCoverImage>(BookCoverImage.Library(LIBRARY_URL))
        val isFileRequested = AtomicBoolean()
        val loader = coverLoader { request ->
            if (request.data is File) {
                isFileRequested.set(true)
                awaitCancellation()
            }
            redCover(request)
        }
        rule.setContent { TestImageCover(image, loader) }
        waitForColor(Color.Red)

        rule.runOnIdle { image = BookCoverImage.Stored(FILE_NAME, LIBRARY_URL) }
        rule.waitUntil { isFileRequested.get() }

        assertTrue(Color.Red.toArgb() in capture(COVER).pixels())
    }

    private fun setImageCover(
        image: BookCoverImage,
        loader: ImageLoader = coverLoader { request ->
            if (request.data is File) {
                ErrorResult(image = null, request = request, throwable = IOException())
            } else {
                redCover(request)
            }
        },
    ) = rule.setContent { TestImageCover(image, loader) }

    @Composable
    private fun TestImageCover(image: BookCoverImage, loader: ImageLoader) {
        SizedContent(350.dp) {
            ImageCover(
                image = image,
                size = BookCoverSize.Medium,
                shape = RectangleShape,
                modifier = Modifier
                    .testTag(COVER)
                    .size(BookCoverSize.Medium.width, BookCoverSize.Medium.height),
                imageLoader = loader,
            )
        }
    }

    /** 통신과 파일 대신 [answer]가 답한다. */
    private fun coverLoader(answer: suspend (ImageRequest) -> ImageResult): ImageLoader {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return ImageLoader.Builder(context)
            .components { add(Interceptor { chain -> answer(chain.request) }) }
            .build()
    }

    private fun redCover(request: ImageRequest): ImageResult {
        val bitmap = Bitmap.createBitmap(20, 30, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.Red.toArgb())
        return SuccessResult(image = bitmap.asImage(), request = request)
    }

    private fun waitForColor(color: Color) =
        rule.waitUntil(5_000) { color.toArgb() in capture(COVER).pixels() }

    private fun capture(tag: String): Bitmap =
        rule.onNodeWithTag(tag).captureToImage().asAndroidBitmap()

    private fun Bitmap.pixels(): Set<Int> = IntArray(width * height)
        .also { getPixels(it, 0, width, 0, 0, width, height) }
        .toSet()

    private companion object {
        const val COVER = "cover-image"
        const val FILE_NAME = "00000000-0000-0000-0000-000000000000.jpg"
        const val LIBRARY_URL = "https://www.nl.go.kr/cover.jpg"
    }
}
