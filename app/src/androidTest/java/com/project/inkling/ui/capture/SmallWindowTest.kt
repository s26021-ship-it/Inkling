package com.project.inkling.ui.capture

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 낮은 창에서도 아래쪽 조작에 스크롤해 닿을 수 있어야 한다. */
class SmallWindowTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val host = CaptureTestHost()

    private fun setSmallContent(content: @Composable () -> Unit) {
        rule.setContent {
            InklingTheme {
                Box(Modifier.requiredSize(320.dp, 360.dp)) { content() }
            }
        }
    }

    @Test
    fun capture_manualInputIsReachableByScroll() {
        setSmallContent {
            CaptureRoute(
                onClose = {},
                onPageRecognized = {},
                onChooseBook = {},
                onManualInput = {},
                platform = FakeCapturePlatform(),
                viewModel = host.captureViewModel,
            )
        }

        rule.onNodeWithText("직접 입력하기").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun underline_bottomIsReachableByFingerSwipeOnPage() {
        setSmallContent {
            UnderlineRoute(
                onBack = {},
                onRetake = {},
                onSave = { _, _, _ -> },
                viewModel = host.underlineViewModel,
            )
        }

        repeat(8) {
            rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
                .performTouchInput { swipeUp() }
            rule.waitForIdle()
        }

        rule.onNodeWithText("담은 문장이 여기에 모여요").assertIsDisplayed()
        assertEquals(0, host.underlineViewModel.uiState.value.board.highlights.size)
    }

    private fun setNarrowLargeFontUnderline() {
        rule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then
                    DeviceConfigurationOverride.FontScale(2f),
            ) {
                InklingTheme {
                    UnderlineRoute(
                        onBack = {},
                        onRetake = {},
                        onSave = { _, _, _ -> },
                        viewModel = host.underlineViewModel,
                    )
                }
            }
        }
    }

    private fun page() =
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))

    @Test
    fun underline_largeFontOnNarrowWindow_showsTwoLinesAtFirst() {
        setNarrowLargeFontUnderline()

        val node = page().fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val layout = layouts.single()
        val topPadding = with(layout.layoutInput.density) { 18.dp.toPx() }
        val secondLineBottom = topPadding + layout.getLineBottom(1)

        // boundsInRoot는 스크롤 영역에 잘린 뒤의 크기다.
        val visibleHeight = node.boundsInRoot.height
        assertTrue("$visibleHeight < $secondLineBottom", visibleHeight >= secondLineBottom)
    }

    @Test
    fun underline_largeFontOnNarrowWindow_bottomIsReachableByFingerSwipe() {
        setNarrowLargeFontUnderline()

        repeat(12) {
            page().performTouchInput { swipeUp() }
            rule.waitForIdle()
        }

        rule.onNodeWithText("담은 문장이 여기에 모여요").assertIsDisplayed()
        assertEquals(0, host.underlineViewModel.uiState.value.board.highlights.size)
    }

    @Test
    fun underline_toolsAndListAreReachableByScroll() {
        setSmallContent {
            UnderlineRoute(
                onBack = {},
                onRetake = {},
                onSave = { _, _, _ -> },
                viewModel = host.underlineViewModel,
            )
        }

        rule.onNodeWithText("되돌리기").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("담은 문장이 여기에 모여요").performScrollTo().assertIsDisplayed()
    }
}
