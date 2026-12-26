package com.project.inkling.ui.component

import android.os.SystemClock
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class InklingToastTest {
    @get:Rule
    val rule = createComposeRule(motionTestConfig(scale = 1f))

    private var toast by mutableStateOf<InklingToastMessage?>(null)
    private val risenToastId = mutableStateOf<Long?>(null)
    private val dismissed = mutableListOf<Long>()
    private val actions = mutableListOf<Long>()

    @Composable
    private fun ToastScreen() = InklingTheme {
        InklingToastHost(
            toast = toast,
            onAction = {
                actions += it.id
                toast = null
            },
            onDismiss = {
                dismissed += it.id
                toast = null
            },
            contentPadding = PaddingValues(bottom = 100.dp),
        )
    }

    @Test
    fun toast_disappearsAfterFiveSeconds() {
        toast = InklingToastMessage(id = 1, text = "저장했어요")
        rule.setContent { ToastScreen() }

        rule.mainClock.advanceTimeBy(4_000)
        rule.onNodeWithText("저장했어요").assertExists()

        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithText("저장했어요").assertDoesNotExist()
        assertEquals(listOf(1L), dismissed)
    }

    @Test
    fun newToast_replacesOldOneAndRestartsTime() {
        toast = InklingToastMessage(id = 1, text = "첫 번째")
        rule.setContent { ToastScreen() }
        rule.mainClock.advanceTimeBy(4_000)

        rule.runOnIdle { toast = InklingToastMessage(id = 2, text = "두 번째") }
        rule.onNodeWithText("첫 번째").assertDoesNotExist()

        rule.mainClock.advanceTimeBy(4_000)
        rule.onNodeWithText("두 번째").assertExists()
        assertEquals(emptyList<Long>(), dismissed)
    }

    @Test
    fun pressStartedOnOldToast_doesNotTriggerNewToastAction() {
        toast = InklingToastMessage(id = 1, text = "삭제했어요", actionLabel = "되돌리기")
        rule.setContent { ToastScreen() }
        rule.onNodeWithText("되돌리기").performTouchInput { down(center) }

        rule.runOnIdle { toast = InklingToastMessage(id = 2, text = "삭제했어요", actionLabel = "되돌리기") }
        rule.waitForIdle()
        rule.onNodeWithText("되돌리기").performTouchInput { up() }

        rule.runOnIdle { assertEquals(emptyList<Long>(), actions) }
    }

    @Test
    fun newToastWithSameText_isNewNodeForScreenReader() {
        toast = InklingToastMessage(id = 1, text = "삭제했어요")
        rule.setContent { ToastScreen() }
        val oldNodeId = rule.onNodeWithText("삭제했어요").fetchSemanticsNode().id

        rule.runOnIdle { toast = InklingToastMessage(id = 2, text = "삭제했어요") }

        assertNotEquals(oldNodeId, rule.onNodeWithText("삭제했어요").fetchSemanticsNode().id)
    }

    @Test
    fun screenReader_canDismissToast() {
        toast = InklingToastMessage(id = 3, text = "삭제했어요", actionLabel = "되돌리기")
        rule.setContent { ToastScreen() }

        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)

        rule.runOnIdle { assertEquals(listOf(3L), dismissed) }
        rule.onNodeWithText("삭제했어요").assertDoesNotExist()
    }

    @Test
    fun action_reportsToastAndIsNotDismissedAgain() {
        toast = InklingToastMessage(id = 7, text = "삭제했어요", actionLabel = "되돌리기")
        rule.setContent { ToastScreen() }

        rule.onNodeWithText("되돌리기").performClick()
        rule.mainClock.advanceTimeBy(6_000)

        rule.runOnIdle {
            assertEquals(listOf(7L), actions)
            assertEquals(emptyList<Long>(), dismissed)
        }
    }

    @Test
    fun recreatedScreen_keepsOriginalDeadline() {
        toast = InklingToastMessage(id = 1, text = "저장했어요")
        val restorationTester = StateRestorationTester(rule)
        restorationTester.setContent { ToastScreen() }
        rule.waitForIdle()

        // 끝나는 시각은 기기 시계로 정하므로 실제로 기다린 뒤 다시 만든다.
        SystemClock.sleep(2_000)
        restorationTester.emulateSavedInstanceStateRestore()
        rule.mainClock.advanceTimeBy(3_200)

        rule.onNodeWithText("저장했어요").assertDoesNotExist()
    }

    @Test
    fun longerAccessibilityTimeout_keepsToastLonger() {
        toast = InklingToastMessage(id = 1, text = "저장했어요")
        val slowReader = object : AccessibilityManager {
            override fun calculateRecommendedTimeoutMillis(
                originalTimeoutMillis: Long,
                containsIcons: Boolean,
                containsText: Boolean,
                containsControls: Boolean,
            ) = 30_000L
        }
        rule.setContent {
            CompositionLocalProvider(LocalAccessibilityManager provides slowReader) { ToastScreen() }
        }

        rule.mainClock.advanceTimeBy(20_000)
        rule.onNodeWithText("저장했어요").assertExists()
        rule.mainClock.advanceTimeBy(11_000)
        rule.onNodeWithText("저장했어요").assertDoesNotExist()
    }

    @Test
    fun toastCard_sits16dpAboveBottomPadding() {
        toast = InklingToastMessage(id = 1, text = "저장했어요")
        rule.setContent { ToastScreen() }

        val cardBottom = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
            .getUnclippedBoundsInRoot().bottom
        val rootBottom = rule.onRoot().getUnclippedBoundsInRoot().bottom
        assertEquals(100f + 16f, (rootBottom - cardBottom).value, 1f)
    }

    @Test
    fun toast_risesAndSinksWithoutBeingPressable() {
        rule.setContent { ToastScreen() }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        showToast(InklingToastMessage(id = 1, text = "삭제했어요", actionLabel = "되돌리기"))
        rule.mainClock.advanceTimeByFrame()
        assertTrue("${sunkBy()}", sunkBy() > 4f)
        rule.mainClock.advanceTimeBy(300)
        assertEquals(0f, sunkBy(), 0.5f)

        val action = rule.onNodeWithText("되돌리기").getUnclippedBoundsInRoot()
        showToast(null)
        rule.mainClock.advanceTimeBy(48)
        // 아직 그려지고 있지만 화면 읽기에는 없다.
        rule.onNodeWithText("삭제했어요", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("삭제했어요").assertDoesNotExist()
        rule.onRoot().performTouchInput {
            click(Offset(action.left.toPx() + 20, action.top.toPx() + 20))
        }
        rule.mainClock.advanceTimeBy(300)
        assertEquals(emptyList<Long>(), actions)
    }

    @Test
    fun newToastDuringLeaving_replacesOldOneAtOnce() {
        toast = InklingToastMessage(id = 1, text = "첫 번째")
        rule.setContent { ToastScreen() }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        showToast(null)
        rule.mainClock.advanceTimeBy(48)
        showToast(InklingToastMessage(id = 2, text = "두 번째"))
        rule.mainClock.advanceTimeByFrame()

        rule.onNodeWithText("두 번째").assertExists()
        assertTrue("${sunkBy()}", sunkBy() > 4f)
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("두 번째").assertExists()
        assertEquals(0f, sunkBy(), 0.5f)
    }

    @Test
    fun sameToastOnAnotherScreen_doesNotRiseAgain() {
        var screen by mutableStateOf(0)
        toast = InklingToastMessage(id = 1, text = "삭제했어요")
        rule.setContent {
            key(screen) {
                InklingTheme {
                    InklingToastHost(
                        toast = toast,
                        onAction = {},
                        onDismiss = {},
                        contentPadding = PaddingValues(bottom = 100.dp),
                        risenToastId = risenToastId,
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { screen = 1 }
        rule.mainClock.advanceTimeByFrame()

        assertEquals(0f, sunkBy(), 0.5f)
    }

    @Test
    fun recreatedScreen_doesNotRaiseToastAgain() {
        toast = InklingToastMessage(id = 1, text = "저장했어요")
        val restorationTester = StateRestorationTester(rule)
        restorationTester.setContent { ToastScreen() }
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        restorationTester.emulateSavedInstanceStateRestore()
        rule.mainClock.advanceTimeByFrame()

        assertEquals(0f, sunkBy(), 0.5f)
    }

    @Test
    fun sameIdAfterToastIsGone_risesAgain() {
        toast = InklingToastMessage(id = 1, text = "고쳤어요")
        rule.setContent { ToastScreen() }
        rule.waitForIdle()
        rule.runOnIdle { toast = null }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        showToast(InklingToastMessage(id = 1, text = "고쳤어요"))
        rule.mainClock.advanceTimeByFrame()

        assertTrue("${sunkBy()}", sunkBy() > 4f)
    }

    private fun showToast(message: InklingToastMessage?) = rule.runOnUiThread { toast = message }

    /** 제자리보다 아래로 내려가 있는 거리(dp) */
    private fun sunkBy(): Float {
        val card = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
            .getUnclippedBoundsInRoot()
        val restingBottom = rule.onRoot().getUnclippedBoundsInRoot().bottom - 116.dp
        return (card.bottom - restingBottom).value
    }
}
