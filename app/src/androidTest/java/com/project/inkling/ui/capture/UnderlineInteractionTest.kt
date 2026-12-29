package com.project.inkling.ui.capture

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class UnderlineInteractionTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val host = CaptureTestHost()
    private var backCount = 0
    private var retakeCount = 0
    private var saved: List<String>? = null

    private val viewModel get() = host.underlineViewModel
    private val quotes get() = viewModel.uiState.value.quotes.map { it.text }

    @Before
    fun setContent() {
        rule.setContent {
            InklingTheme {
                UnderlineRoute(
                    onBack = { backCount++ },
                    onRetake = { retakeCount++ },
                    onSave = { picked, _, _ -> saved = picked },
                    viewModel = viewModel,
                )
            }
        }
    }

    private fun page(): SemanticsNodeInteraction =
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        return layouts.single()
    }

    /** [fragment]의 첫 글자(또는 [atEnd]면 마지막 글자) 가운데. 글 영역의 여백을 더한다. */
    private fun positionOf(fragment: String, atEnd: Boolean = false): Offset {
        val layout = page().layout()
        val start = layout.layoutInput.text.indexOf(fragment)
        check(start >= 0) { "글에 없음: $fragment" }
        val box = layout.getBoundingBox(if (atEnd) start + fragment.length - 1 else start)
        val origin = with(rule.density) { Offset(36.dp.toPx(), 18.dp.toPx()) }
        val inward = if (atEnd) box.width * 0.4f else -box.width * 0.4f
        return box.center + origin + Offset(inward, 0f)
    }

    private fun tap(fragment: String) {
        val position = positionOf(fragment)
        page().performTouchInput { click(position + Offset(4f, 0f)) }
        rule.waitForIdle()
    }

    private fun drag(from: Offset, to: Offset) {
        page().performTouchInput {
            down(from)
            moveTo(Offset((from.x + to.x) / 2, (from.y + to.y) / 2))
            moveTo(to)
            up()
        }
        rule.waitForIdle()
    }

    @Test
    fun tap_picksSentenceAcrossLines_andSavesInPickOrder() {
        rule.onNodeWithText("선택 문장 저장하기").assertIsNotEnabled()

        tap("장미에게 들인")
        tap("그는 오래도록")

        rule.onNodeWithText("선택 문장 저장하기").assertIsEnabled().performClick()
        assertEquals(
            listOf(
                "네 장미를 그토록 소중하게 만든 건 네가 장미에게 들인 시간이야.",
                "그는 오래도록 창밖을 바라보았다.",
            ),
            saved,
        )
    }

    @Test
    fun tap_onPageMarginDoesNothing() {
        page().performTouchInput { click(Offset(4f, height - 4f)) }
        rule.waitForIdle()

        assertEquals(emptyList<String>(), quotes)
    }

    @Test
    fun drag_paintsOnlyRubbedCharacters_andEraserRemovesPart() {
        drag(positionOf("나뭇잎은"), positionOf("나뭇잎은", atEnd = true))
        assertEquals(listOf("나뭇잎은"), quotes)

        rule.onNodeWithText("지우개").performClick()
        drag(positionOf("잎은"), positionOf("잎은", atEnd = true))
        assertEquals(listOf("나뭇"), quotes)

        tap("나뭇")
        assertEquals(emptyList<String>(), quotes)
        rule.onNodeWithText("되돌리기").performClick()
        assertEquals(listOf("나뭇"), quotes)
    }

    @Test
    fun endHandle_dragExtendsHighlight_asOneUndoStep() {
        tap("그는 오래도록")
        val layout = page().layout()
        val period = layout.getBoundingBox(layout.layoutInput.text.indexOf('.'))
        val handle = with(rule.density) {
            // 끝 손잡이 아래쪽, 48dp 누름 영역 안에서 잡는다.
            Offset(period.right + 36.dp.toPx() + 4.dp.toPx(), period.bottom + 18.dp.toPx() + 8.dp.toPx())
        }
        val target = positionOf("바람이", atEnd = true)
        val textEnd = positionOf("다.", atEnd = true)

        drag(handle, handle + (target - textEnd))

        assertEquals(listOf("그는 오래도록 창밖을 바라보았다. 바람이"), quotes)
        rule.onNodeWithText("되돌리기").performClick()
        assertEquals(listOf("그는 오래도록 창밖을 바라보았다."), quotes)
    }

    @Test
    fun startHandle_dragShortensHighlight() {
        tap("그는 오래도록")
        val first = page().layout().getBoundingBox(0)
        val handle = with(rule.density) {
            Offset(first.left + 36.dp.toPx() - 7.dp.toPx(), first.bottom + 18.dp.toPx())
        }
        val distance = positionOf("창밖을") - positionOf("그는")

        drag(handle, handle + distance)

        assertEquals(listOf("창밖을 바라보았다."), quotes)
    }

    @Test
    fun rubbingNextSentence_nearEndHandle_paintsInsteadOfResizing() {
        tap("그는 오래도록")

        drag(positionOf("바람이"), positionOf("바람이", atEnd = true))

        assertEquals(listOf("그는 오래도록 창밖을 바라보았다.", "바람이"), quotes)
    }

    @Test
    fun removeButton_removesPickedSentence() {
        tap("그는 오래도록")

        rule.onNodeWithContentDescription("1번 문장 빼기").performClick()

        assertEquals(emptyList<String>(), quotes)
        rule.onNodeWithText("마음에 남은 문장을 눌러보세요").assertIsDisplayed()
    }

    @Test
    fun screenReader_addsSentenceWithCustomAction() {
        val action = page().fetchSemanticsNode().config[SemanticsActions.CustomActions].first()
        assertEquals("그는 오래도록 창밖을 바라보았다. 담기", action.label)

        rule.runOnIdle { action.action() }
        rule.waitForIdle()

        assertEquals(listOf("그는 오래도록 창밖을 바라보았다."), quotes)
        assertEquals(
            "담은 문장 1개",
            page().fetchSemanticsNode().config[SemanticsProperties.StateDescription],
        )
    }

    @Test
    fun back_withoutHighlight_leavesAtOnce() {
        rule.onNodeWithContentDescription("뒤로").performClick()

        assertEquals(1, backCount)
    }

    @Test
    fun leaving_withHighlight_asksFirst() {
        tap("그는 오래도록")

        Espresso.pressBack()
        rule.onNodeWithText("밑줄 긋기를 그만둘까요?").assertIsDisplayed()
        // 강조 버튼은 오른쪽에 그려지며 남는 동작이 그 자리에 있어야 한다.
        val keep = rule.onNodeWithText("계속 긋기").fetchSemanticsNode().boundsInRoot
        val leave = rule.onNodeWithText("나가기").fetchSemanticsNode().boundsInRoot
        assertTrue(keep.left > leave.left)
        rule.onNodeWithText("계속 긋기").performClick()
        assertEquals(0, backCount)

        rule.onNodeWithText("다시 찍기").performClick()
        rule.onNodeWithText("나가기").performClick()

        assertEquals(1, retakeCount)
        assertEquals(0, backCount)
    }
}
