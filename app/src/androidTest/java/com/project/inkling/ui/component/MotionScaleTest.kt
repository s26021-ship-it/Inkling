package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.project.inkling.ui.bookshelf.detail.JustSavedQuoteCard
import com.project.inkling.ui.home.HomeContentFixture
import com.project.inkling.ui.home.HomeScreen
import com.project.inkling.ui.theme.InklingColors
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 기기의 애니메이션 배율이 0이면 움직이지 않고 두 프레임 안에 마지막 모습이 되는지 본다. */
class MotionScaleTest {
    @get:Rule
    val rule = createComposeRule(motionTestConfig(scale = 0f))

    private fun advanceTwoFrames() = repeat(2) { rule.mainClock.advanceTimeByFrame() }

    @Test
    fun toast_appearsAndLeavesAtOnce() {
        var toast by mutableStateOf<InklingToastMessage?>(null)
        rule.setContent {
            InklingTheme {
                Box(Modifier.fillMaxSize()) { InklingToastHost(toast, {}, {}, PaddingValues()) }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { toast = InklingToastMessage(id = 1, text = "저장했어요") }
        advanceTwoFrames()

        val card = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
            .getUnclippedBoundsInRoot()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        assertEquals(16f, (root.bottom - card.bottom).value, 1f)

        rule.runOnUiThread { toast = null }
        advanceTwoFrames()
        rule.mainClock.advanceTimeByFrame()

        rule.onNodeWithText("저장했어요", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(1, rule.onRoot().captureToImage().toPixelMap().colors().size)
    }

    @Test
    fun toggle_movesAtOnce() {
        var checked by mutableStateOf(false)
        rule.setContent {
            SizedContent(48.dp) { InklingToggle(checked, Modifier.testTag("toggle")) }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { checked = true }
        advanceTwoFrames()

        val pixels = rule.onNodeWithTag("toggle").captureToImage().toPixelMap()
        assertEquals(InklingColors().action.primary, pixels[pixels.width / 6, pixels.height / 2])
        assertEquals(InklingColors().surface.card, pixels[pixels.width * 5 / 6, pixels.height / 2])
    }

    @Test
    fun button_isPressedAndReleasedAtOnce() {
        rule.setContent {
            SizedContent(200.dp) {
                InklingPrimaryButton("저장하기", {}, Modifier.fillMaxWidth().testTag("button"))
            }
        }
        fun pixels() = rule.onNodeWithTag("button").captureToImage().toPixelMap()
        fun containerColor() = pixels().let { it[it.width / 2, it.height / 8] }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        rule.onNodeWithTag("button").performTouchInput { down(center) }
        advanceTwoFrames()
        assertEquals(InklingColors().action.pressed, containerColor())
        // 폭 400px(200dp)이 0.98배로 줄면 양쪽이 4px씩 들어간다.
        assertEquals(4, pixels().buttonEdge())

        rule.onNodeWithTag("button").performTouchInput { up() }
        advanceTwoFrames()
        assertEquals(InklingColors().action.primary, containerColor())
        assertEquals(0, pixels().buttonEdge())
    }

    @Test
    fun bookInfo_expandsAndCollapsesAtOnce() {
        var isExpanded by mutableStateOf(false)
        rule.setContent {
            SizedContent(350.dp) {
                Box(Modifier.testTag("info")) {
                    BookInfoSection(isExpanded, {}, publisher = "민음사")
                }
            }
        }
        fun height() = rule.onNodeWithTag("info").getUnclippedBoundsInRoot().height.value
        rule.waitForIdle()
        val collapsedHeight = height()
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { isExpanded = true }
        advanceTwoFrames()
        val expandedHeight = height()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(expandedHeight, height(), 0f)
        rule.onNodeWithText("민음사").assertExists()

        rule.runOnUiThread { isExpanded = false }
        advanceTwoFrames()
        assertEquals(collapsedHeight, height(), 0f)
    }

    @Test
    fun dailyQuote_changesAtOnce() {
        var content by mutableStateOf(HomeContentFixture)
        rule.setContent {
            InklingTheme { HomeScreen(content, {}, {}, {}, {}, {}, {}, {}) }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        val dailyQuote = HomeContentFixture.dailyQuote!!

        rule.runOnUiThread {
            content = content.copy(
                dailyQuote = dailyQuote.copy(
                    quote = dailyQuote.quote.copy(id = "new", text = "새 문장"),
                ),
            )
        }
        advanceTwoFrames()
        val changed = rule.onRoot().captureToImage().asAndroidBitmap()
        rule.mainClock.advanceTimeBy(1_000)

        assertTrue(changed.sameAs(rule.onRoot().captureToImage().asAndroidBitmap()))
    }

    @Test
    fun savedUnderline_isWholeAsSoonAsNothingCoversIt() {
        var isCovered by mutableStateOf(true)
        var starts = 0
        rule.setContent {
            SizedContent(350.dp) {
                Box(Modifier.testTag("card")) {
                    JustSavedQuoteCard(
                        text = "그는 오래도록 창밖을 바라보았다.",
                        detail = "오늘",
                        onClick = {},
                        onMoreClick = {},
                        isUnderlinePending = true,
                        isCovered = isCovered,
                        onUnderlineStarted = { starts++ },
                    )
                }
            }
        }
        fun card() = rule.onNodeWithTag("card").captureToImage().asAndroidBitmap()
        rule.waitForIdle()
        val waiting = card()
        assertEquals(0, starts)
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { isCovered = false }
        advanceTwoFrames()
        val drawn = card()
        rule.mainClock.advanceTimeBy(1_000)

        assertFalse(waiting.sameAs(drawn))
        assertTrue(drawn.sameAs(card()))
        assertEquals(1, starts)
    }

    private fun PixelMap.colors(): Set<Color> =
        (0 until width step 4).flatMapTo(mutableSetOf()) { x ->
            (0 until height step 4).map { y -> this[x, y] }
        }
}
