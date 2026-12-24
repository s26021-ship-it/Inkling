package com.project.inkling.ui.share

import android.content.ContentUris
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ShareScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val events = mutableListOf<String>()

    @Test
    fun actions_areReported_andMissingOptionsAreDisabled() {
        compose.setContent { Screen(ShareContentFixture.copy(page = null, isPageIncluded = false)) }

        compose.onNodeWithContentDescription("뒤로").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("쪽수 넣기").assertIsNotEnabled().assertIsOff()
        compose.onNodeWithText("나의 생각 넣기").assertIsNotEnabled()
        compose.onNodeWithText("이미지 저장").performClick()
        compose.onNodeWithText("공유하기").performClick()

        assertEquals(listOf("back", "save", "share"), events)
    }

    @Test
    fun exportCard_is1080By1350_andHiddenFromSemantics() {
        lateinit var layer: GraphicsLayer
        compose.setContent {
            layer = rememberGraphicsLayer()
            Screen(ShareContentFixture, layer)
        }

        compose.onNodeWithText("쪽수 넣기").assertIsOn()
        // 화면에 보이는 카드 하나만 읽힌다.
        assertEquals(
            1,
            compose.onAllNodesWithText("헤르만 헤세, 『데미안』 98쪽", substring = true)
                .fetchSemanticsNodes()
                .size,
        )
        compose.waitForIdle()
        val bitmap = runBlocking(kotlinx.coroutines.Dispatchers.Main) {
            layer.toImageBitmap().asAndroidBitmap()
        }.copy(Bitmap.Config.ARGB_8888, false)

        assertEquals(1080, bitmap.width)
        assertEquals(1350, bitmap.height)
        // 카드 바탕이 실제로 그려졌는지 가장자리 안쪽 색으로 확인한다.
        assertEquals(0xFF1F2A44.toInt(), bitmap.getPixel(20, 675))
        context.openFileOutput("export-card.png", 0).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun exporter_savesPublishedImageToGallery() = runBlocking {
        val exporter = AndroidShareImageExporter(context)
        val before = galleryIds()

        assertTrue(exporter.saveToGallery(sampleImage()))

        val added = galleryIds() - before
        assertEquals(1, added.size)
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, added.first())
        assertNotNull(context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream))
        context.contentResolver.delete(uri, null, null)
        Unit
    }

    @Test
    fun exporter_leavesNothingWhenWritingFails() = runBlocking {
        val exporter = AndroidShareImageExporter(context)
        val before = galleryIds()

        assertEquals(false, exporter.saveToGallery { false })
        assertEquals(null, exporter.createShareUri { false })

        assertEquals(before, galleryIds())
    }

    @Test
    fun exporter_createsReadableContentUri() = runBlocking {
        val exporter = AndroidShareImageExporter(context)

        val uri = checkNotNull(exporter.createShareUri(sampleImage())).toUri()

        assertEquals("content", uri.scheme)
        assertEquals("${context.packageName}.sharecards", uri.authority)
        assertEquals("image/png", context.contentResolver.getType(uri))
        assertNotNull(context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream))
        Unit
    }

    private fun sampleImage() = ShareCardImage { output ->
        Bitmap.createBitmap(4, 5, Bitmap.Config.ARGB_8888)
            .compress(Bitmap.CompressFormat.PNG, 100, output)
    }

    // 이 앱이 넣은 그림은 권한 없이 조회된다.
    private fun galleryIds(): Set<Long> {
        val ids = mutableSetOf<Long>()
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?",
            arrayOf("Inkling_%"),
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getLong(0)
        }
        return ids
    }

    @Composable
    private fun Screen(uiState: ShareUiState, layer: GraphicsLayer? = null) {
        InklingTheme {
            ShareScreen(
                uiState = uiState,
                onBackClick = { events += "back" },
                onBackgroundSelected = {},
                onCustomColorClick = { events += "custom" },
                onColorPickerDismissed = {},
                onPageIncludedChange = {},
                onThoughtIncludedChange = {},
                onSaveClick = { events += "save" },
                onShareClick = { events += "share" },
                onNoticeDismissed = {},
                cardLayer = layer,
            )
        }
    }
}

internal val ShareContentFixture = ShareUiState.Content(
    quote = "새는 알에서\n나오려고 투쟁한다.\n알은 세계이다.",
    bookTitle = "데미안",
    author = "헤르만 헤세",
    page = 98,
    thought = null,
    backgroundArgb = 0xFF1F2A44.toInt(),
    isPageIncluded = true,
    isThoughtIncluded = false,
)
