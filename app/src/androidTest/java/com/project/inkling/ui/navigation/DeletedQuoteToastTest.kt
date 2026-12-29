package com.project.inkling.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.project.inkling.di.MemoryRecordsRule
import com.project.inkling.ui.component.motionTestConfig
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** 문장을 지우고 돌아간 홈에서 토스트가 올라오고, 화면을 옮길 때는 다시 올라오지 않는지 본다. */
class DeletedQuoteToastTest {
    private val rule = createAndroidComposeRule<ComponentActivity>(motionTestConfig(scale = 1f))

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MemoryRecordsRule()).around(rule)

    private val toast = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)

    @Test
    fun deletedQuoteToast_risesOnceOnHome() {
        rule.setContent { InklingTheme { InklingNavDisplay(rememberAppStacks()) } }
        rule.waitUntil(TIMEOUT_MILLIS) { isShown("오늘의 문장") }
        rule.onNodeWithText("오늘의 문장", substring = true).performClick()
        rule.onNodeWithContentDescription("문장 더보기").performClick()
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("삭제하기").performClick()
        val firstBottomOnHome = advanceUntilToast()
        val restingBottomOnHome = settledToastBottom()
        assertTrue(
            "$firstBottomOnHome $restingBottomOnHome",
            firstBottomOnHome > restingBottomOnHome + 4f,
        )

        rule.onNode(hasText("책장") and isSelectable()).performClick()
        advanceUntilShown("별점순")
        assertStaysStill()

        rule.onNodeWithContentDescription("책 추가").performClick()
        advanceUntilShown("책 직접 등록")
        assertStaysStill()

        // 되돌리면 토스트가 남지 않는다.
        rule.onNodeWithText("되돌리기").performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNode(toast).assertDoesNotExist()
    }

    private fun assertStaysStill() {
        val first = toastBottom()
        assertEquals(settledToastBottom(), first, 0.5f)
    }

    private fun settledToastBottom(): Float {
        rule.mainClock.advanceTimeBy(400)
        return toastBottom()
    }

    private fun toastBottom(): Float =
        rule.onNode(toast).getUnclippedBoundsInRoot().bottom.value

    private fun advanceUntilToast(): Float {
        advanceUntilShown("최근에 모은 문장")
        return toastBottom()
    }

    // 닫히는 화면의 토스트가 한두 프레임 함께 있어 하나만 남을 때까지 기다린다.
    private fun advanceUntilShown(text: String) = advanceUntil(text) {
        isShown(text) && rule.onAllNodes(toast).fetchSemanticsNodes().size == 1
    }

    private fun isShown(text: String): Boolean =
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun advanceUntil(name: String, isReached: () -> Boolean) {
        repeat(MAX_FRAMES) {
            if (isReached()) return
            rule.mainClock.advanceTimeByFrame()
            Thread.sleep(1)
        }
        error("'$name'이 나타나지 않는다")
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_FRAMES = 120
    }
}
