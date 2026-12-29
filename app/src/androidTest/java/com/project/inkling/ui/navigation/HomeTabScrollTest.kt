package com.project.inkling.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.project.inkling.di.MemoryRecordsRule
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** 탭을 오가도 홈의 스크롤 위치가 남는지 본다. debug 견본 데이터를 쓴다. */
class HomeTabScrollTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MemoryRecordsRule()).around(compose)

    private val scrollable = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    @Test
    fun switchingTabs_keepsScrollPositionOfBothTabs() {
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then
                    DeviceConfigurationOverride.FontScale(2f),
            ) {
                InklingTheme { InklingNavDisplay(rememberAppStacks()) }
            }
        }
        waitForText(HOME_TEXT)
        val home = scrollDown()

        selectTab("책장")
        assertShown(shown = BOOKS_TEXT, hidden = HOME_TEXT)
        val books = scrollDown()

        selectTab("오늘")
        tab("책장").assertIsNotSelected()
        tab("오늘").assertIsSelected()
        compose.onNodeWithText(BOOKS_TEXT, substring = true).assertDoesNotExist()
        assertEquals(home, scrollPosition(), 0f)

        selectTab("책장")
        tab("책장").assertIsSelected()
        compose.onNodeWithText("최근에 모은 문장").assertDoesNotExist()
        assertEquals(books, scrollPosition(), 0f)
    }

    /** 화면 제목과 글자가 같아 선택할 수 있는 노드만 탭으로 본다. */
    private fun tab(name: String) = compose.onNode(hasText(name) and isSelectable())

    private fun scrollDown(): Float {
        compose.onNode(scrollable).performTouchInput { swipeUp() }
        compose.waitForIdle()
        return scrollPosition().also { assertTrue("스크롤할 내용이 있다", it > 0f) }
    }

    private fun selectTab(name: String) {
        tab(name).performClick()
        compose.waitForIdle()
    }

    private fun assertShown(shown: String, hidden: String) {
        tab("책장").assertIsSelected()
        compose.onNodeWithText(shown, substring = true).assertExists()
        compose.onNodeWithText(hidden).assertDoesNotExist()
    }

    private fun scrollPosition(): Float = compose.onNode(scrollable)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .value()

    private fun waitForText(text: String) {
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val HOME_TEXT = "최근에 모은 문장"

        // 책장 목록을 내린 뒤에도 그려져 있는 상단바 제목이다. 탭 이름 '책장'과 구별한다.
        const val BOOKS_TEXT = "7권"
    }
}
