package com.project.inkling.ui.capture

import android.graphics.Color
import android.os.SystemClock
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CaptureInteractionTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var recognizedCount = 0
    private var manualCount = 0
    private var settingsCount = 0
    private var isShown by mutableStateOf(true)

    private object UnreadableSource : CaptureSource {
        override val viewfinderLineWidths = emptyList<Int>()

        override suspend fun recognizedPage(): BookPage? = null
    }

    private fun setRoute(host: CaptureTestHost, isCameraAvailable: Boolean = true) {
        rule.runOnUiThread { rule.activity.enableAppEdgeToEdge() }
        rule.setContent {
            InklingTheme {
                if (isShown) {
                    CaptureRoute(
                        onClose = {},
                        onPageRecognized = { recognizedCount++ },
                        onChooseBook = {},
                        onManualInput = { manualCount++ },
                        onOpenSettings = { settingsCount++ },
                        isCameraAvailable = isCameraAvailable,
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
        setRoute(CaptureTestHost(), isCameraAvailable = false)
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
        setRoute(CaptureTestHost(source = UnreadableSource))

        rule.onNodeWithText("사진 고르기").performClick()
        rule.onNodeWithText("글자를 읽지 못했어요").assertIsDisplayed()
        rule.onNodeWithText("다시 찍기").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("글자를 읽지 못했어요").assertDoesNotExist()
        assertEquals(0, recognizedCount)
    }

    @Test
    fun failureSheet_manualInput_runsAfterSheetCloses() {
        setRoute(CaptureTestHost(source = UnreadableSource))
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
        setRoute(CaptureTestHost(), isCameraAvailable = false)

        rule.onNodeWithText("카메라를 쓸 수 없어요").assertIsDisplayed()
        rule.onNodeWithText("설정 열기").performClick()
        rule.waitForIdle()

        assertEquals(1, settingsCount)
        rule.onNodeWithContentDescription("사진 찍기").performClick()
        rule.onNodeWithText("카메라를 쓸 수 없어요").assertIsDisplayed()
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
