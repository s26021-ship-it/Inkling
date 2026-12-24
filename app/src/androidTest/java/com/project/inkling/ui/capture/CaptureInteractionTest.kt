package com.project.inkling.ui.capture

import android.graphics.Color
import android.os.SystemClock
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CaptureInteractionTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var recognizedCount = 0
    private var manualCount = 0
    private var isShown by mutableStateOf(true)

    private var closeCount = 0
    private var platform = FakeCapturePlatform()

    private fun unreadableHost() = CaptureTestHost(recognizer = FakeRecognizer(null))

    private fun setRoute(
        host: CaptureTestHost,
        permission: CameraPermission = CameraPermission.GRANTED,
    ) {
        platform.permission = permission
        rule.runOnUiThread { rule.activity.enableAppEdgeToEdge() }
        rule.setContent {
            InklingTheme {
                if (isShown) {
                    CaptureRoute(
                        onClose = { closeCount++ },
                        onPageRecognized = { recognizedCount++ },
                        onChooseBook = {},
                        onManualInput = { manualCount++ },
                        platform = platform,
                        viewModel = host.captureViewModel,
                    )
                }
            }
        }
    }

    private fun isStatusBarAppearanceLight(): Boolean = rule.runOnUiThread<Boolean> {
        val window = rule.activity.window
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
    }

    @Test
    fun systemBarIcons_areLightOnlyWhileShown() {
        setRoute(CaptureTestHost())
        rule.waitForIdle()
        assertEquals(false, isStatusBarAppearanceLight())

        isShown = false
        rule.waitForIdle()

        assertEquals(true, isStatusBarAppearanceLight())
    }

    @Test
    fun sheet_keepsStatusBarIconsLight() {
        setRoute(CaptureTestHost(), permission = CameraPermission.DENIED)
        rule.onNodeWithText("카메라를 쓸 수 없어요").assertIsDisplayed()
        rule.waitForIdle()
        // 시스템 바 아이콘 색은 창의 값을 읽어서는 알 수 없어 화면의 점을 본다.
        SystemClock.sleep(1_500)

        val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val statusBarHeight = rule.runOnUiThread<Int> {
            rule.activity.window.decorView.rootWindowInsets
                .getInsets(WindowInsets.Type.statusBars()).top
        }
        val brightest = (0 until statusBarHeight).maxOf { y ->
            (0 until screenshot.width).maxOf { x ->
                Color.luminance(screenshot.getPixel(x, y))
            }
        }

        assertTrue("상태바 아이콘이 어둡다: $brightest", brightest > 0.5f)
    }

    @Test
    fun shutter_withSamplePage_movesOn() {
        setRoute(CaptureTestHost())

        rule.onNodeWithContentDescription("사진 찍기").performClick()
        rule.waitForIdle()

        assertEquals(1, recognizedCount)
    }

    @Test
    fun shutter_withoutText_showsSheet_andRunsActionAfterClosing() {
        setRoute(unreadableHost())

        rule.onNodeWithText("사진 고르기").performClick()
        rule.onNodeWithText("글자를 읽지 못했어요").assertIsDisplayed()
        rule.onNodeWithText("다시 찍기").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("글자를 읽지 못했어요").assertDoesNotExist()
        assertEquals(0, recognizedCount)
    }

    @Test
    fun failureSheet_manualInput_runsAfterSheetCloses() {
        setRoute(unreadableHost())
        rule.onNodeWithText("사진 고르기").performClick()
        rule.onNodeWithText("글자를 읽지 못했어요").assertIsDisplayed()

        // 화면에도 같은 글의 버튼이 있어 시트 것을 고른다.
        rule.onNode(hasText("직접 입력하기") and hasAnyAncestor(isDialog())).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("글자를 읽지 못했어요").assertDoesNotExist()
        assertEquals(1, manualCount)
    }

    @Test
    fun noCamera_showsSheet_andOpensSettings() {
        setRoute(CaptureTestHost(), permission = CameraPermission.DENIED)

        rule.onNodeWithText("카메라를 쓸 수 없어요").assertIsDisplayed()
        rule.onNodeWithText("설정 열기").performClick()
        rule.waitForIdle()

        assertEquals(1, platform.settingsCount)
        rule.onNodeWithContentDescription("사진 찍기").performClick()
        rule.onNodeWithText("카메라를 쓸 수 없어요").assertIsDisplayed()
    }

    @Test
    fun recognizing_showsProgress_disablesControls_andCloseCancels() {
        val result = CompletableDeferred<BookPage?>()
        val host = CaptureTestHost(
            recognizer = object : PageRecognizer {
                override suspend fun recognize(image: PageImage): BookPage? = result.await()
            },
        )
        setRoute(host)

        rule.onNodeWithContentDescription("사진 찍기").performClick()

        rule.onNodeWithText("글자를 읽고 있어요").assertIsDisplayed()
        rule.onNodeWithContentDescription("사진 찍기").assertIsNotEnabled()
        rule.onNodeWithText("사진 고르기").assertIsNotEnabled()

        rule.onNodeWithContentDescription("닫기").performClick()
        result.complete(SamplePage)
        rule.waitForIdle()

        rule.onNodeWithText("글자를 읽고 있어요").assertDoesNotExist()
        assertEquals(1, closeCount)
        assertEquals(0, recognizedCount)
    }

    @Test
    fun manualInput_whileRecognizing_cancels_soLateResultDoesNotMoveOn() {
        val result = CompletableDeferred<BookPage?>()
        val host = CaptureTestHost(
            recognizer = object : PageRecognizer {
                override suspend fun recognize(image: PageImage): BookPage? = result.await()
            },
        )
        setRoute(host)
        rule.onNodeWithContentDescription("사진 찍기").performClick()
        rule.onNodeWithText("글자를 읽고 있어요").assertIsDisplayed()

        rule.onNodeWithText("직접 입력하기").performClick()
        result.complete(SamplePage)
        rule.waitForIdle()

        rule.onNodeWithText("글자를 읽고 있어요").assertDoesNotExist()
        assertEquals(1, manualCount)
        assertEquals(0, recognizedCount)
        assertEquals(null, host.pageStore.latest.value)
    }

    @Test
    fun flash_togglesStateDescription() {
        setRoute(CaptureTestHost())
        val flash = rule.onNodeWithContentDescription("플래시")
        flash.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "꺼짐"))

        flash.performClick()

        flash.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "켜짐"))
    }

    @Test
    fun cameraFailure_isExplained_apartFromSheets() {
        platform = FakeCapturePlatform(cameraStatus = CameraStatus.FAILED)
        setRoute(CaptureTestHost())

        rule.onNodeWithText("카메라를 열지 못했어요").assertIsDisplayed()
        rule.onNodeWithContentDescription("사진 찍기").assertIsNotEnabled()
        rule.onNodeWithText("카메라를 쓸 수 없어요").assertDoesNotExist()
        rule.onNodeWithText("글자를 읽지 못했어요").assertDoesNotExist()
    }

    @Test
    fun iconButtons_haveNamesAndTouchSize() {
        setRoute(CaptureTestHost())

        listOf("닫기", "플래시").forEach { name ->
            rule.onNodeWithContentDescription(name)
                .assertTouchWidthIsEqualTo(48.dp)
                .assertTouchHeightIsEqualTo(48.dp)
        }
    }
}
