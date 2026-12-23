package com.project.inkling.ui.component

import android.os.SystemClock
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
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
import org.junit.Rule
import org.junit.Test

class InklingToastTest {
    @get:Rule
    val rule = createComposeRule()

    private var toast by mutableStateOf<InklingToastMessage?>(null)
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
}
