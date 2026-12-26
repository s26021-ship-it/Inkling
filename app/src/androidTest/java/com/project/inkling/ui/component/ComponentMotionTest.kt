package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.project.inkling.ui.theme.InklingColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 토글, 버튼 누름, 책 정보 펼침의 중간 모습과 마지막 모습. 토스트는 [InklingToastTest]가 본다. */
class ComponentMotionTest {
    @get:Rule
    val rule = createComposeRule(motionTestConfig(scale = 1f))

    private val colors = InklingColors()

    @Test
    fun button_clicksAtItsEdgeWhilePressedSmaller() {
        var clicks = 0
        rule.setContent {
            SizedContent(350.dp) {
                InklingPrimaryButton(
                    text = "저장하기",
                    onClick = { clicks++ },
                    modifier = Modifier.fillMaxWidth().testTag("button"),
                )
            }
        }

        listOf(1f, 699f).forEach { x ->
            rule.onNodeWithTag("button").performTouchInput {
                down(Offset(x, centerY))
                advanceEventTime(300)
                moveBy(Offset(0f, 1f))
                up()
            }
            rule.waitForIdle()
        }

        assertEquals(2, clicks)
    }

    @Test
    fun quickTapInsideScroll_clicksAtOnceAndStillShowsPress() {
        var clicks = 0
        rule.setContent {
            SizedContent(350.dp) {
                Column(Modifier.height(200.dp).verticalScroll(rememberScrollState())) {
                    InklingPrimaryButton(
                        text = "저장하기",
                        onClick = { clicks++ },
                        modifier = Modifier.fillMaxWidth().testTag("button"),
                    )
                    Box(Modifier.height(600.dp))
                }
            }
        }
        rule.waitForIdle()
        assertEquals(0, shrunkBy())
        rule.mainClock.autoAdvance = false

        rule.onNodeWithTag("button").performTouchInput { click() }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(1, clicks)

        val samples = (1..25).map {
            rule.mainClock.advanceTimeByFrame()
            shrunkBy()
        }
        assertEquals("$samples", PRESSED_EDGE_PX, samples.max())
        assertEquals("$samples", 0, samples.last())
        assertEquals(colors.action.primary, containerColor())
    }

    @Test
    fun heldPress_returnsWhenCancelled() {
        rule.setContent {
            SizedContent(350.dp) {
                InklingPrimaryButton("저장하기", {}, Modifier.fillMaxWidth().testTag("button"))
            }
        }
        rule.waitForIdle()
        assertEquals(0, shrunkBy())
        rule.mainClock.autoAdvance = false

        rule.onNodeWithTag("button").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        assertEquals(PRESSED_EDGE_PX, shrunkBy())
        assertEquals(colors.action.pressed, containerColor())

        rule.onNodeWithTag("button").performTouchInput { cancel() }
        rule.mainClock.advanceTimeBy(200)
        assertEquals(0, shrunkBy())
        assertEquals(colors.action.primary, containerColor())
    }

    @Test
    fun pressCancelledMidway_returnsWithoutFinishing() {
        rule.setContent {
            SizedContent(350.dp) {
                InklingPrimaryButton("저장하기", {}, Modifier.fillMaxWidth().testTag("button"))
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        rule.onNodeWithTag("button").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(32)
        val halfway = shrunkBy()
        assertTrue("$halfway", halfway in 1 until PRESSED_EDGE_PX)

        rule.onNodeWithTag("button").performTouchInput { cancel() }
        val samples = (1..20).map {
            rule.mainClock.advanceTimeByFrame()
            shrunkBy()
        }
        assertTrue("$halfway $samples", samples.max() < PRESSED_EDGE_PX)
        assertEquals("$samples", 0, samples.last())
        assertEquals(colors.action.primary, containerColor())
    }

    @Test
    fun rapidTaps_clickEveryTimeAndComeBackToRest() {
        var clicks = 0
        rule.setContent {
            SizedContent(350.dp) {
                InklingPrimaryButton(
                    text = "저장하기",
                    onClick = { clicks++ },
                    modifier = Modifier.fillMaxWidth().testTag("button"),
                )
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        val samples = (1..5).flatMap { tap ->
            rule.onNodeWithTag("button").performTouchInput { click() }
            rule.mainClock.advanceTimeByFrame()
            assertEquals(tap, clicks)
            List(2) {
                rule.mainClock.advanceTimeByFrame()
                shrunkBy()
            }
        }
        assertTrue("$samples", samples.max() in 1..PRESSED_EDGE_PX)

        rule.mainClock.advanceTimeBy(400)
        assertEquals(5, clicks)
        assertEquals(0, shrunkBy())
        assertEquals(colors.action.primary, containerColor())
    }

    @Test
    fun disabledButton_changesColorAtOnce() {
        var enabled by mutableStateOf(true)
        rule.setContent {
            SizedContent(350.dp) {
                InklingPrimaryButton("저장하기", {}, Modifier.testTag("button"), enabled = enabled)
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { enabled = false }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()

        assertEquals(colors.action.disabled, containerColor())
    }

    @Test
    fun toggle_restsWhereEachStateNeedsIt() {
        // 손잡이 가운데(dp)와 그 색, 반대쪽 바탕색
        data class Rest(val thumbCenter: Float, val thumb: Color, val track: Color)

        val rests = mapOf(
            (true to true) to Rest(34f, colors.surface.card, colors.action.primary),
            (false to true) to Rest(16f, colors.text.secondary, colors.bg.page),
            (true to false) to Rest(34f, colors.surface.card, colors.action.disabled),
            (false to false) to Rest(14f, colors.surface.card, colors.action.disabled),
        )
        var state by mutableStateOf(true to true)
        var direction by mutableStateOf(LayoutDirection.Ltr)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                SizedContent(48.dp) {
                    InklingToggle(state.first, Modifier.testTag("toggle"), enabled = state.second)
                }
            }
        }

        LayoutDirection.entries.forEach { newDirection ->
            rests.forEach { (newState, rest) ->
                rule.runOnIdle {
                    state = newState
                    direction = newDirection
                }
                val pixels = rule.onNodeWithTag("toggle").captureToImage().toPixelMap()
                fun at(xDp: Float) = pixels[
                    (xDp / 48 * pixels.width).toInt(),
                    pixels.height / 2,
                ]
                val isRtl = newDirection == LayoutDirection.Rtl
                val thumbCenter = if (isRtl) 48 - rest.thumbCenter else rest.thumbCenter
                val name = "$newDirection $newState"
                assertEquals(name, rest.thumb, at(thumbCenter))
                assertEquals(name, rest.track, at(48 - thumbCenter))
            }
        }
    }

    @Test
    fun toggle_movesThroughTheMiddleAndTurnsBack() {
        var checked by mutableStateOf(false)
        rule.setContent {
            SizedContent(48.dp) { InklingToggle(checked, Modifier.testTag("toggle")) }
        }
        fun trackColor() = rule.onNodeWithTag("toggle").captureToImage().toPixelMap()
            .let { it[it.width / 2, it.height / 7] }
        rule.waitForIdle()
        assertEquals(colors.bg.page, trackColor())
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { checked = true }
        rule.mainClock.advanceTimeBy(48)
        val halfway = trackColor()
        assertTrue("$halfway", halfway != colors.bg.page && halfway != colors.action.primary)

        rule.runOnUiThread { checked = false }
        rule.mainClock.advanceTimeBy(300)
        assertEquals(colors.bg.page, trackColor())
    }

    @Test
    fun bookInfo_growsThenHidesTextWhileCollapsing() {
        var isExpanded by mutableStateOf(false)
        rule.setContent {
            SizedContent(350.dp) {
                Box(Modifier.testTag("info")) {
                    BookInfoSection(isExpanded, { isExpanded = it }, publisher = "민음사")
                }
            }
        }
        fun height() = rule.onNodeWithTag("info").getUnclippedBoundsInRoot().height.value
        rule.waitForIdle()
        val collapsedHeight = height()
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { isExpanded = true }
        rule.mainClock.advanceTimeBy(64)
        val growingHeight = height()
        rule.mainClock.advanceTimeBy(300)
        val expandedHeight = height()
        assertTrue("$growingHeight", growingHeight in collapsedHeight + 1..expandedHeight - 1)

        rule.runOnUiThread { isExpanded = false }
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithText("책 정보")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "접힘"))
        assertTrue(height() > collapsedHeight)
        rule.onNodeWithText("민음사").assertDoesNotExist()

        rule.mainClock.advanceTimeBy(300)
        assertEquals(collapsedHeight, height(), 0f)
        rule.onNodeWithText("민음사", useUnmergedTree = true).assertDoesNotExist()
    }

    private fun shrunkBy(): Int =
        rule.onNodeWithTag("button").captureToImage().toPixelMap().buttonEdge()

    private fun containerColor(): Color = rule.onNodeWithTag("button").captureToImage().toPixelMap()
        .let { it[it.width / 2, it.height / 8] }

    private companion object {
        // 폭 700px(350dp)이 0.98배로 줄면 양쪽이 7px씩 들어간다.
        const val PRESSED_EDGE_PX = 7
    }
}

/** 왼쪽 끝에서 버튼 바탕이 시작하기까지의 픽셀 수. 버튼이 줄어들면 커진다. */
internal fun PixelMap.buttonEdge(): Int {
    val container = this[width / 8, height / 2]
    return (0 until width).first { x -> this[x, height / 2] == container }
}
