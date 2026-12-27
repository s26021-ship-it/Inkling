package com.project.inkling.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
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
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.draft.inMemoryDraftModule
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.di.appModules
import com.project.inkling.di.startInklingKoin
import com.project.inkling.ui.component.motionTestConfig
import com.project.inkling.ui.theme.InklingColors
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/** 한 문장을 저장한 뒤 밑줄이 언제 그어지는지 본다. 알림 안내 시트가 뜨면 다 내려간 뒤에 한 번 긋는다. */
class SavedUnderlineTest {
    private val rule = createAndroidComposeRule<ComponentActivity>(motionTestConfig(scale = 1f))

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(FreshSettingsRule()).around(rule)

    private lateinit var stacks: AppStacks

    @Test
    fun withoutGuide_drawsAtOnceAndOnlyOnce() {
        skipGuide()
        showSavedQuote()

        val amounts = (1..40).map {
            rule.mainClock.advanceTimeByFrame()
            underlineAmount()
        }
        val whole = amounts.last()
        assertTrue("$amounts", whole > 0 && amounts.first() < whole / 2)
        assertTrue("$amounts", amounts.any { it in whole / 10..whole * 9 / 10 })
        // 가장자리가 부드럽게 그려져 몇 점은 줄 수 있다.
        assertTrue("$amounts", amounts.zipWithNext().all { (before, after) -> after >= before - 5 })

        // 문장 상세에 다녀와도 처음부터 다 그은 모습이다.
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
        assertEquals(whole, underlineAmount())
    }

    @Test
    fun twoLineQuote_drawsLinesInOrder() {
        skipGuide()
        showSavedQuote(quoteId = TWO_LINE_QUOTE_ID)

        val lines = (1..40).map {
            rule.mainClock.advanceTimeByFrame()
            val rows = underlineRows(TWO_LINE_QUOTE)
            // 밑줄은 줄마다 글자 아래에 있어 높이의 반으로 나누면 줄이 갈린다.
            rows.take(rows.size / 2).sum() to rows.drop(rows.size / 2).sum()
        }

        val (wholeFirst, wholeSecond) = lines.last()
        assertTrue("$lines", wholeFirst > 0 && wholeSecond > 0)
        assertTrue("$lines", lines.any { (first, second) -> first > 0 && second == 0 })
        // 둘째 줄이 보이기 시작하면 첫 줄은 이미 다 그어져 있다.
        lines.filter { (_, second) -> second > 0 }.forEach { (first, _) ->
            assertEquals("$lines", wholeFirst, first)
        }
        assertTrue("$lines", lines.any { (_, second) -> second in 1 until wholeSecond * 9 / 10 })
    }

    @Test
    fun guideClosedByLater_drawsAfterSheetIsGone() = assertDrawsAfterClosing {
        rule.onNodeWithText("나중에").performClick()
    }

    @Test
    fun guideClosedByCloseButton_drawsAfterSheetIsGone() = assertDrawsAfterClosing {
        rule.onNodeWithContentDescription("닫기").performClick()
    }

    @Test
    fun guideClosedByDragging_drawsAfterSheetIsGone() = assertDrawsAfterClosing {
        rule.onNodeWithText("매일 하나씩", substring = true, useUnmergedTree = true)
            .performTouchInput { swipeDown(startY = centerY, endY = centerY + 2_000f) }
    }

    @Test
    fun guideClosedByBack_drawsAfterSheetIsGone() = assertDrawsAfterClosing {
        rule.mainClock.autoAdvance = true
        Espresso.pressBack()
        rule.mainClock.autoAdvance = false
    }

    @Test
    fun guideRecreatedWhileShown_stillDrawsAfterClosing() {
        val restorationTester = StateRestorationTester(rule)
        showSavedQuote(restorationTester)
        waitForGuide()

        restorationTester.emulateSavedInstanceStateRestore()
        waitForGuide()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(0, underlineAmount())

        rule.onNodeWithText("나중에").performClick()
        advanceUntil { !isShown(GUIDE_BUTTON) }
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(underlineAmount() > 0)
    }

    private fun assertDrawsAfterClosing(close: () -> Unit) {
        showSavedQuote()
        waitForGuide()
        rule.mainClock.advanceTimeBy(1_500)
        assertEquals(0, underlineAmount())

        close()
        advanceUntil {
            isShown(GUIDE_BUTTON).also { if (it) assertEquals(0, underlineAmount()) }.not()
        }

        rule.mainClock.advanceTimeBy(1_000)
        val whole = underlineAmount()
        assertTrue("$whole", whole > 0)
        // 정렬을 바꿔 카드를 다시 그려도 다시 긋지 않는다.
        rule.onNodeWithText("쪽수순").performClick()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(whole, underlineAmount())
    }

    private fun skipGuide() = runBlocking {
        KoinPlatform.getKoin().get<SettingsRepository>().markNotificationGuideSeen()
    }

    private fun showSavedQuote(
        restorationTester: StateRestorationTester? = null,
        quoteId: String = QUOTE_ID,
    ) {
        val content = @Composable {
            InklingTheme { InklingNavDisplay(rememberAppStacks().also { stacks = it }) }
        }
        restorationTester?.setContent(content) ?: rule.setContent(content)
        rule.waitUntil(TIMEOUT_MILLIS) { isShown("최근에 모은 문장") }
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            stacks.navigator.finishSave(AppKey.Home, BOOK_ID, listOf(quoteId))
        }
        advanceUntil { isShown(SAVED_BADGE) }
    }

    private fun waitForGuide() = advanceUntil { isShown(GUIDE_BUTTON) }

    /** 방금 저장한 카드의 글 자리에 있는 밑줄 색 점의 수 */
    private fun underlineAmount(): Int = underlineRows(QUOTE).sum()

    private fun underlineRows(quote: String): List<Int> {
        val pixels = rule.onNode(hasText(quote), useUnmergedTree = true)
            .captureToImage()
            .toPixelMap()
        val underline = InklingColors().border.control
        return (0 until pixels.height).map { y ->
            (0 until pixels.width).count { x -> pixels[x, y] == underline }
        }
    }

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

    /** 알림 안내를 아직 보지 않은 설정으로 시작한다. 설정은 메모리에만 두고 끝나면 앱의 구성으로 되돌린다. */
    private class FreshSettingsRule : ExternalResource() {
        private val context = InstrumentationRegistry.getInstrumentation().targetContext

        override fun before() {
            stopKoin()
            startKoin {
                androidContext(context)
                modules(
                    appModules + inMemoryDraftModule + module {
                        single<SettingsRepository> { get<InMemorySettingsRepository>() }
                    },
                )
            }
        }

        override fun after() {
            stopKoin()
            startInklingKoin(context)
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_FRAMES = 300
        const val BOOK_ID = "sample-book-little-prince"
        const val QUOTE_ID = "sample-quote-little-prince-1"
        const val QUOTE = "가장 중요한 것은 눈에 보이지 않아."
        const val TWO_LINE_QUOTE_ID = "sample-quote-little-prince-3"
        const val TWO_LINE_QUOTE = "네 장미를 그토록 소중하게 만든 건\n네가 장미에게 들인 시간이야."
        const val SAVED_BADGE = "방금 저장"
        const val GUIDE_BUTTON = "알림 받기"
    }
}
