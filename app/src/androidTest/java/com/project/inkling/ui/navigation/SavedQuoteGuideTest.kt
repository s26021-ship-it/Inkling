package com.project.inkling.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.espresso.Espresso
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.di.MemoryRecordsRule
import com.project.inkling.ui.component.motionTestConfig
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/** 한 문장을 저장한 뒤 알림 안내 시트가 뜨고 닫히는지, 아래의 방금 저장한 카드가 그대로인지 본다. */
class SavedQuoteGuideTest {
    // 알림 안내를 아직 보지 않은 설정으로 시작한다. 설정은 메모리에만 둔다.
    private val memorySettings = module {
        single<SettingsRepository> { get<InMemorySettingsRepository>() }
    }

    private val rule = createAndroidComposeRule<ComponentActivity>(motionTestConfig(scale = 1f))

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MemoryRecordsRule(memorySettings)).around(rule)

    private lateinit var stacks: AppStacks

    @Test
    fun guideAlreadySeen_showsOnlySavedCard() {
        skipGuide()
        showSavedQuote()

        rule.mainClock.advanceTimeBy(1_500)

        assertFalse(isShown(GUIDE_BUTTON))
        assertSavedCardIsShown()
    }

    @Test
    fun guideClosedByLater_leavesSavedCard() = assertClosesOnce {
        rule.onNodeWithText("나중에").performClick()
    }

    @Test
    fun guideClosedByCloseButton_leavesSavedCard() = assertClosesOnce {
        rule.onNodeWithContentDescription("닫기").performClick()
    }

    @Test
    fun guideClosedByDragging_leavesSavedCard() = assertClosesOnce {
        rule.onNodeWithText("매일 하나씩", substring = true, useUnmergedTree = true)
            .performTouchInput { swipeDown(startY = centerY, endY = centerY + 2_000f) }
    }

    @Test
    fun guideClosedByBack_leavesSavedCard() = assertClosesOnce {
        rule.mainClock.autoAdvance = true
        Espresso.pressBack()
        rule.mainClock.autoAdvance = false
    }

    @Test
    fun guideRecreatedWhileShown_isShownAgainAndCloses() {
        val restorationTester = StateRestorationTester(rule)
        showSavedQuote(restorationTester)
        waitForGuide()

        restorationTester.emulateSavedInstanceStateRestore()
        waitForGuide()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(isShown(GUIDE_BUTTON))

        rule.onNodeWithText("나중에").performClick()
        advanceUntil { !isShown(GUIDE_BUTTON) }
        assertStaysClosed()
    }

    @Test
    fun returningFromQuoteDetail_keepsSavedCardWithoutGuide() {
        showSavedQuote()
        waitForGuide()
        rule.onNodeWithText("나중에").performClick()
        advanceUntil { !isShown(GUIDE_BUTTON) }

        rule.runOnUiThread {
            stacks.navigator.push(stacks.navigator.top, AppKey.QuoteDetail(QUOTE_ID))
        }
        advanceUntil { !isShown(SAVED_BADGE) }
        rule.runOnUiThread { stacks.navigator.back() }
        // 닫히는 문장 상세에도 같은 글이 있어 하나만 남을 때까지 기다린다.
        advanceUntil {
            val quotes = rule.onAllNodesWithText(QUOTE, useUnmergedTree = true)
            isShown(SAVED_BADGE) && quotes.fetchSemanticsNodes().size == 1
        }

        assertStaysClosed()
    }

    private fun assertClosesOnce(close: () -> Unit) {
        showSavedQuote()
        waitForGuide()
        rule.mainClock.advanceTimeBy(1_500)
        assertTrue(isShown(GUIDE_BUTTON))

        close()
        advanceUntil { !isShown(GUIDE_BUTTON) }

        assertStaysClosed()
        // 정렬을 바꿔 카드를 다시 그려도 안내가 다시 뜨지 않는다.
        rule.onNodeWithText("쪽수순").performClick()
        assertStaysClosed()
    }

    private fun assertStaysClosed() {
        rule.mainClock.advanceTimeBy(1_000)
        assertFalse(isShown(GUIDE_BUTTON))
        assertSavedCardIsShown()
    }

    private fun assertSavedCardIsShown() {
        assertTrue(isShown(SAVED_BADGE))
        rule.onNode(hasText(QUOTE), useUnmergedTree = true).assertExists()
    }

    private fun skipGuide() = runBlocking {
        KoinPlatform.getKoin().get<SettingsRepository>().markNotificationGuideSeen()
    }

    private fun showSavedQuote(restorationTester: StateRestorationTester? = null) {
        val content = @Composable {
            InklingTheme { InklingNavDisplay(rememberAppStacks().also { stacks = it }) }
        }
        restorationTester?.setContent(content) ?: rule.setContent(content)
        rule.waitUntil(TIMEOUT_MILLIS) { isShown("최근에 모은 문장") }
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            stacks.navigator.finishSave(AppKey.Home, BOOK_ID, listOf(QUOTE_ID))
        }
        advanceUntil { isShown(SAVED_BADGE) }
    }

    private fun waitForGuide() = advanceUntil { isShown(GUIDE_BUTTON) }

    private fun isShown(text: String): Boolean =
        rule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun advanceUntil(isReached: () -> Boolean) {
        repeat(MAX_FRAMES) {
            if (isReached()) return
            rule.mainClock.advanceTimeByFrame()
            Thread.sleep(2)
        }
        error("기다린 상태가 되지 않았다")
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_FRAMES = 300
        const val BOOK_ID = "sample-book-little-prince"
        const val QUOTE_ID = "sample-quote-little-prince-1"
        const val QUOTE = "가장 중요한 것은 눈에 보이지 않아."
        const val SAVED_BADGE = "방금 저장"
        const val GUIDE_BUTTON = "알림 받기"
    }
}
