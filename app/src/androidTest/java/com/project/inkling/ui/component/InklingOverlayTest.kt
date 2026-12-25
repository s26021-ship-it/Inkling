package com.project.inkling.ui.component

import android.graphics.Insets
import android.view.WindowInsets
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.click
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class InklingOverlayTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var isOpen by mutableStateOf(true)
    private var dismissCount = 0
    private val onDismiss = {
        dismissCount++
        isOpen = false
    }

    private fun setSheet(onDismissRequest: () -> Unit = onDismiss) = rule.setContent {
        InklingTheme {
            if (isOpen) {
                InklingSheet(title = "문장 더보기", onDismissRequest = onDismissRequest) { close ->
                    InklingPrimaryButton("고르기", onClick = close)
                    Spacer(Modifier.height(2_000.dp))
                    Text("마지막 줄")
                }
            }
        }
    }

    private fun setDialog(description: String = "되돌릴 수 없어요.") = rule.setContent {
        InklingTheme {
            if (isOpen) {
                InklingDialog(
                    title = "책을 삭제할까요?",
                    description = description,
                    confirmAction = InklingButtonAction("삭제하기", onClick = {}),
                    dismissAction = InklingButtonAction("취소", onClick = onDismiss),
                    onDismissRequest = onDismiss,
                    isDestructive = true,
                )
            }
        }
    }

    @Test
    fun sheet_hasPaneTitleAndKeepsHeaderWhileContentScrolls() {
        setSheet()

        rule.onNodeWithText("마지막 줄").performScrollTo().assertIsDisplayed()

        rule.onNode(hasPaneTitle("문장 더보기")).assertExists()
        rule.onNodeWithContentDescription("닫기").assertIsDisplayed()
    }

    @Test
    fun sheet_titleRowIs44dpTallAbove12dpGap() {
        setSheet()

        val title = rule.onNodeWithText("문장 더보기").getBoundsInRoot()
        val firstContent = rule.onNodeWithText("고르기").getBoundsInRoot()
        val titleCenter = (title.top + title.bottom) / 2
        assertEquals(44f / 2 + 12f, (firstContent.top - titleCenter).value, 1f)
    }

    @Test
    fun sheet_closeButtonDismissesOnce() {
        setSheet()

        rule.onNodeWithContentDescription("닫기").performClick()

        rule.runOnIdle { assertEquals(1, dismissCount) }
        rule.onNodeWithText("문장 더보기").assertDoesNotExist()
    }

    @Test
    fun sheet_repeatedCloseDismissesOnce() {
        var calls = 0
        setSheet { calls++ }
        val close = rule.onNodeWithContentDescription("닫기")
        rule.mainClock.autoAdvance = false

        repeat(60) {
            close.performSemanticsAction(SemanticsActions.OnClick)
            rule.mainClock.advanceTimeByFrame()
        }

        assertEquals(1, calls)
    }

    @Test
    fun sheet_secondTapWhileHidingStillDismisses() {
        var calls = 0
        setSheet { calls++ }
        val choice = rule.onNodeWithText("고르기")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        choice.performTouchInput { click() }
        rule.mainClock.advanceTimeBy(48)
        // 내려가는 중의 터치가 시트를 붙잡으면 골라 둔 동작이 다음 닫기 때 실행된다.
        choice.performTouchInput { click() }
        rule.mainClock.advanceTimeBy(2_000)

        assertEquals(1, calls)
    }

    @Test
    fun sheet_usesLatestDismissCallback() {
        val calls = mutableListOf<String>()
        var callback by mutableStateOf({ calls += "처음"; Unit })
        rule.setContent {
            InklingTheme { InklingSheet(title = "문장 더보기", onDismissRequest = callback) {} }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("닫기").performSemanticsAction(SemanticsActions.OnClick)
        rule.mainClock.advanceTimeByFrame()

        rule.runOnUiThread { callback = { calls += "나중" } }
        rule.mainClock.advanceTimeBy(1_000)

        assertEquals(listOf("나중"), calls)
    }

    @Test
    fun sheet_canCloseAgainAfterCloseIsInterruptedByDrag() {
        setSheet()
        val title = rule.onNodeWithText("문장 더보기")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("닫기").performSemanticsAction(SemanticsActions.OnClick)
        repeat(4) { rule.mainClock.advanceTimeByFrame() }

        title.performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, -40f)) }
            up()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        title.assertIsDisplayed()
        assertEquals(0, dismissCount)

        rule.onNodeWithContentDescription("닫기").performClick()
        rule.runOnIdle { assertEquals(1, dismissCount) }
    }

    @Test
    fun sheet_contentCloseAndBackDismissOnce() {
        setSheet()
        rule.onNodeWithText("고르기").performClick()
        rule.runOnIdle { assertEquals(1, dismissCount) }

        rule.runOnIdle { isOpen = true }
        rule.onNodeWithText("문장 더보기").assertIsDisplayed()
        Espresso.pressBack()
        rule.runOnIdle { assertEquals(2, dismissCount) }
    }

    @Test
    fun dialog_keepsButtonsVisibleWithLongText() {
        setDialog(description = "아주 긴 설명도 버튼을 밀어내지 않아요. ".repeat(200))

        rule.onNode(hasPaneTitle("책을 삭제할까요?")).assertExists()
        rule.onNodeWithText("취소").assertIsDisplayed()
        rule.onNodeWithText("삭제하기").assertIsDisplayed()
    }

    @Test
    fun dialog_isAtMost310dpWideAndBackDismisses() {
        setDialog()
        val card = rule.onNode(hasPaneTitle("책을 삭제할까요?")).getBoundsInRoot()
        assertEquals(310f, card.width.value, 1f)

        Espresso.pressBack()

        rule.runOnIdle { assertEquals(1, dismissCount) }
    }

    @Test
    fun dialog_doesNotMoveOrShrinkForKeyboard() {
        setDialog()
        val card = rule.onNode(hasPaneTitle("책을 삭제할까요?"))
        dispatchInsets(left = 0, right = 0, bottom = 24)
        val withoutKeyboard = card.getBoundsInRoot()

        dispatchInsets(left = 0, right = 0, bottom = 24, keyboard = 400)

        assertEquals(withoutKeyboard, card.getBoundsInRoot())
    }

    @Test
    fun sheet_avoidsNavigationBarAndSideCutout() {
        setSheet()
        rule.waitForIdle()
        dispatchInsets(left = 100, right = 80, bottom = 48)
        val root = rule.activity.resources.displayMetrics.run { widthPixels / density }.dp

        rule.onNodeWithText("문장 더보기").assertIsDisplayed()
        assertTrue(rule.onNodeWithText("문장 더보기").getBoundsInRoot().left >= 100.dp)
        val close = rule.onNodeWithContentDescription("닫기").getBoundsInRoot()
        assertTrue(close.right <= root - 80.dp)
        val windowHeight = rule.activity.window.decorView.height
        val density = rule.activity.resources.displayMetrics.density
        val lastLine = rule.onNodeWithText("마지막 줄").performScrollTo().getUnclippedBoundsInRoot()
        assertTrue(lastLine.bottom <= (windowHeight / density - 48).dp)
    }

    /** 다이얼로그와 시트는 창이 따로라 열린 모든 창에 같은 시스템 영역을 보낸다. */
    private fun dispatchInsets(left: Int, right: Int, bottom: Int, keyboard: Int = 0) {
        val density = rule.activity.resources.displayMetrics.density
        fun px(dp: Int) = (dp * density).toInt()
        val insets = WindowInsets.Builder()
            .setInsets(WindowInsets.Type.displayCutout(), Insets.of(px(left), 0, 0, 0))
            .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, px(right), px(bottom)))
            .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, px(keyboard)))
            .build()
        rule.runOnUiThread {
            WindowInspector.getGlobalWindowViews().forEach { it.dispatchApplyWindowInsets(insets) }
        }
        rule.waitForIdle()
    }

    private fun hasPaneTitle(title: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)
}
