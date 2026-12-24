package com.project.inkling.ui.component

import android.text.InputType
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.centerLeft
import androidx.compose.ui.test.centerRight
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.topRight
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ColorPickerSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private val confirmed = mutableListOf<Color>()
    private var dismissCount = 0

    @Composable
    private fun Sheet() = InklingTheme {
        ColorPickerSheet(
            initialColor = Color(0xFF3D4F78),
            guide = "안내",
            onColorConfirmed = { confirmed += it },
            onDismissRequest = { dismissCount++ },
        )
    }

    private val panel get() = rule.onNodeWithContentDescription("채도와 밝기", substring = true)
    private val hueBar get() = rule.onNodeWithContentDescription("색상")
    private val code get() = rule.onNode(hasSetTextAction())
    private val confirm get() = rule.onNodeWithText("이 색으로 바꾸기")

    @Test
    fun confirm_returnsColorAndCloses() {
        rule.setContent { Sheet() }

        confirm.performClick()

        rule.runOnIdle {
            assertEquals(listOf(Color(0xFF3D4F78)), confirmed)
            assertEquals(1, dismissCount)
        }
    }

    @Test
    fun invalidCode_showsReasonAndDisablesConfirm() {
        rule.setContent { Sheet() }

        code.performTextReplacement("#3D4")
        confirm.assertIsNotEnabled()
        rule.onNodeWithText("6자리 코드를 입력해주세요", substring = true).assertExists()

        code.performTextReplacement("#ff0000")
        confirm.assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals(listOf(Color.Red), confirmed) }
    }

    @Test
    fun draggingPanel_changesColorWithoutMovingSheet() {
        rule.setContent { Sheet() }
        val before = panel.getUnclippedBoundsInRoot()

        panel.performTouchInput {
            down(topRight.copy(x = right - 1f, y = 1f))
            repeat(10) { moveBy(center.copy(x = 0f, y = height / 10f)) }
        }
        assertEquals(before, panel.getUnclippedBoundsInRoot())
        panel.performTouchInput { up() }

        rule.runOnIdle { assertEquals(0, dismissCount) }
        rule.onNodeWithText("#000000").assertExists()
    }

    @Test
    fun hueSurvivesBlackAndGray() {
        rule.setContent { Sheet() }
        code.performTextReplacement("#000000")

        panel.performTouchInput {
            down(topRight.copy(x = right - 1f, y = 0f))
            up()
        }

        // #3D4F78의 색상(약 222도)이 남아 있어야 순색도 파랑이다.
        confirm.performClick()
        rule.runOnIdle {
            val hue = confirmed.single().toHsv().hue
            assertEquals(222f, hue, 1f)
        }
    }

    @Test
    fun hueBar_is48dpTallAndAdjustable() {
        rule.setContent { Sheet() }

        hueBar.assertTouchHeightIsEqualTo(48.dp)
        hueBar.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        // 채도와 밝기는 그대로 두고 색상만 빨강으로 바뀐다.
        rule.onNodeWithText("#783D3D").assertExists()
    }

    @Test
    fun panelAndHueBar_areInPlatformAccessibilityTree() {
        rule.setContent { Sheet() }
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        var nodes = emptyList<AccessibilityNodeInfo>()
        // 시트 창이 활성 창이 되고 접근성 트리가 채워지는 때는 Compose의 대기와 따로 움직인다.
        rule.waitUntil(timeoutMillis = 10_000) {
            nodes = uiAutomation.rootInActiveWindow?.descendants().orEmpty()
            nodes.any { it.contentDescription == "색상" }
        }

        assertTrue(nodes.any { it.contentDescription?.startsWith("채도와 밝기") == true })
        val hueBar = nodes.single { it.contentDescription == "색상" }
        assertEquals("222도", hueBar.stateDescription)
        assertTrue(AccessibilityAction.ACTION_SCROLL_FORWARD in hueBar.actionList)
        assertTrue(AccessibilityAction.ACTION_SET_PROGRESS in hueBar.actionList)
    }

    @Test
    fun codeField_usesUppercaseAsciiKeyboardWithoutAutoCorrect() {
        lateinit var view: View
        rule.setContent {
            view = LocalView.current
            InklingTheme {
                ColorPickerContent(rememberColorPickerState(Color.Red), "안내", onConfirmClick = {})
            }
        }
        code.performClick()

        val editorInfo = EditorInfo()
        rule.runOnIdle { view.onCreateInputConnection(editorInfo) }

        val inputType = editorInfo.inputType
        assertTrue(inputType and InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS != 0)
        assertEquals(0, inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        assertTrue(editorInfo.imeOptions and EditorInfo.IME_FLAG_FORCE_ASCII != 0)
    }

    private fun AccessibilityNodeInfo.descendants(): List<AccessibilityNodeInfo> =
        (0 until childCount).mapNotNull(::getChild).flatMap { listOf(it) + it.descendants() }

    @Test
    fun pickedColor_survivesRecreation() {
        val restorationTester = StateRestorationTester(rule)
        restorationTester.setContent {
            InklingTheme {
                Column {
                    val state = rememberColorPickerState(Color(0xFF3D4F78))
                    ColorPickerContent(state, "안내", onConfirmClick = { confirmed += state.color })
                }
            }
        }
        hueBar.performTouchInput {
            down(centerLeft)
            moveTo(centerRight)
            up()
        }
        rule.waitForIdle()
        confirm.performClick()

        restorationTester.emulateSavedInstanceStateRestore()

        confirm.performClick()
        rule.runOnIdle { assertEquals(confirmed[0], confirmed[1]) }
    }
}
