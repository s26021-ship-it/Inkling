package com.project.inkling.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.component.motionTestConfig
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule(motionTestConfig(scale = 1f))

    private val events = mutableListOf<String>()

    @Test
    fun content_reportsEveryAction() {
        show(HomeContentFixture)

        compose.onNodeWithContentDescription("내 정보")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithText("다른 문장").assertTouchHeightIsEqualTo(48.dp).performClick()
        compose.onNodeWithText("공유").assertTouchHeightIsEqualTo(48.dp).performClick()
        compose.onNodeWithText("2026년 12월 21일").assertIsDisplayed()
        compose.onNodeWithText("헤르만 헤세, 98쪽").assertIsDisplayed()
        compose.onNodeWithText("12권").performClick()
        compose.onNodeWithText("48개").performClick()
        compose.onNodeWithText("전체").performClick()
        compose.onNodeWithText("그는 오래도록\n창밖을 바라보았다.").performClick()
        compose.onNodeWithText("오늘").assertIsSelected()
        compose.onNodeWithText("밑줄 긋기").assertIsNotSelected().performClick()
        compose.onNodeWithText("책장").performClick()

        assertEquals(
            listOf(
                "profile",
                "other",
                "share daily",
                "books",
                "all",
                "all",
                "quote second",
                "capture",
                "books",
            ),
            events,
        )
    }

    @Test
    fun otherQuote_readsAndSharesOnlyTheNewOneWhileChanging() {
        var content by mutableStateOf(HomeContentFixture)
        showChanging { content }
        val oldText = HomeContentFixture.dailyQuote!!.quote.text
        compose.mainClock.autoAdvance = false

        compose.runOnUiThread { content = contentWith("new", "첫 줄\n둘째 줄\n셋째 줄") }
        compose.mainClock.advanceTimeBy(64)

        // 사라지는 문장은 화면 읽기에 없고, 카드와 공유는 새 문장으로 간다.
        compose.onNodeWithText(oldText, substring = true).assertDoesNotExist()
        compose.onNodeWithText("공유").performClick()
        compose.onNodeWithText("오늘의 문장", substring = true).performClick()
        compose.mainClock.advanceTimeByFrame()
        assertEquals(listOf("share new", "quote new"), events)

        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithText(oldText, substring = true, useUnmergedTree = true)
            .assertDoesNotExist()
        compose.onNodeWithText("첫 줄", substring = true).assertIsDisplayed()
    }

    @Test
    fun otherQuote_appearsAfterTheOldOneIsGone() {
        // 빈 줄에는 그려지는 것이 없다. 이전 문장은 첫 줄에만, 새 문장은 둘째 줄에만 그려져 따로 잴 수 있다.
        var content by mutableStateOf(contentWith("old", "가나다라마바사\n"))
        showChanging { content }
        val quoteArea = compose.onNodeWithText("가나다라마바사", true, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        fun inks(): Pair<Float, Float> {
            val pixels = compose.onRoot().captureToImage().toPixelMap()
            val middle = quoteArea.center.y
            return pixels.ink(quoteArea.copy(bottom = middle)) to
                pixels.ink(quoteArea.copy(top = middle))
        }
        val (oldInkAtRest, noInk) = inks()
        assertTrue("$oldInkAtRest", oldInkAtRest > 0f)
        assertEquals(0f, noInk, 0f)
        compose.mainClock.autoAdvance = false

        compose.runOnUiThread { content = contentWith("new", "\n가나다라마바사") }
        val frames = (1..30).map {
            compose.mainClock.advanceTimeByFrame()
            inks()
        }

        // 처음 64ms에는 이전 문장만 있고, 두 문장이 함께 보이는 순간은 없다.
        assertTrue("$frames", frames.take(4).all { (old, new) -> old > 0f && new == 0f })
        assertTrue("$frames", frames.none { (old, new) -> old > 0f && new > 0f })
        // 100ms 무렵에는 거의 아무것도 보이지 않는다.
        val faintest = frames.subList(4, 9).minOf { (old, new) -> old + new }
        assertTrue("$oldInkAtRest $frames", faintest < oldInkAtRest / 5)
        val (oldInk, newInk) = frames.last()
        assertEquals(0f, oldInk, 0f)
        assertEquals("$frames", oldInkAtRest, newInk, oldInkAtRest / 10)
    }

    @Test
    fun otherQuote_tappedQuicklyEndsWithTheLastOne() {
        var content by mutableStateOf(HomeContentFixture)
        showChanging { content }
        compose.mainClock.autoAdvance = false

        listOf("둘", "셋", "넷").forEach { name ->
            compose.runOnUiThread { content = contentWith(name, "문장 $name") }
            compose.mainClock.advanceTimeBy(48)
        }
        compose.mainClock.advanceTimeBy(500)

        listOf("둘", "셋").forEach { name ->
            compose.onNodeWithText("문장 $name", substring = true, useUnmergedTree = true)
                .assertDoesNotExist()
        }
        compose.onNodeWithText("문장 넷", substring = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("공유").performClick()
        assertEquals(listOf("share 넷"), events)
    }

    /** [area] 안의 점이 카드 바탕색과 다른 정도의 합. 옅게 비치는 글자도 센다. */
    private fun PixelMap.ink(area: Rect): Float {
        val background = this[area.left.toInt() - BACKGROUND_OFFSET_PX, area.top.toInt()]
        return (area.top.toInt() until area.bottom.toInt()).sumOf { y ->
            (area.left.toInt() until area.right.toInt()).sumOf { x ->
                val color = this[x, y]
                (
                    abs(color.red - background.red) +
                        abs(color.green - background.green) +
                        abs(color.blue - background.blue)
                    ).toDouble()
            }
        }.toFloat()
    }

    private fun contentWith(id: String, text: String): HomeUiState.Content {
        val dailyQuote = HomeContentFixture.dailyQuote!!
        return HomeContentFixture.copy(
            dailyQuote = dailyQuote.copy(quote = dailyQuote.quote.copy(id = id, text = text)),
        )
    }

    @Test
    fun empty_offersFirstCapture() {
        show(HomeUiState.Empty)

        compose.onNodeWithText("아직 모은 문장이 없어요").assertIsDisplayed()
        compose.onNodeWithText("첫 문장 찍기").performClick()

        assertEquals(listOf("capture"), events)
    }

    @Test
    fun loading_showsNeitherEmptyNorContent() {
        show(HomeUiState.Loading)

        compose.onNodeWithText("아직 모은 문장이 없어요").assertDoesNotExist()
        compose.onNodeWithText("최근에 모은 문장").assertDoesNotExist()
    }

    @Test
    fun notificationGuide_showsTimeAndReportsButtons() {
        compose.setContent {
            InklingTheme {
                NotificationGuideContent(
                    notificationTime = LocalTime.of(8, 0),
                    onLaterClick = { events += "later" },
                    onAcceptClick = { events += "accept" },
                )
            }
        }

        compose.onNodeWithText("오전 8:00", substring = true).assertIsDisplayed()
        compose.onNodeWithText("나중에").performClick()
        compose.onNodeWithText("알림 받기").performClick()

        assertEquals(listOf("later", "accept"), events)
    }

    private fun show(uiState: HomeUiState) = showChanging { uiState }

    private fun showChanging(uiState: () -> HomeUiState) {
        compose.setContent {
            InklingTheme {
                HomeScreen(
                    uiState = uiState(),
                    onOtherQuoteClick = { events += "other" },
                    onQuoteClick = { events += "quote $it" },
                    onShareClick = { events += "share $it" },
                    onProfileClick = { events += "profile" },
                    onBooksClick = { events += "books" },
                    onAllQuotesClick = { events += "all" },
                    onCaptureClick = { events += "capture" },
                )
            }
        }
    }

    private companion object {
        // 글자가 자리 밖으로 조금 나갈 수 있어 그보다 왼쪽에서 바탕색을 읽는다.
        const val BACKGROUND_OFFSET_PX = 20
    }
}

internal val HomeContentFixture = HomeUiState.Content(
    dailyQuote = DailyQuoteCardState(
        date = LocalDate.of(2026, 12, 21),
        quote = HomeQuote(
            id = "daily",
            text = "새는 알에서 나오려고 투쟁한다.\n알은 세계이다.",
            bookTitle = "데미안",
            author = "헤르만 헤세",
            coverColor = null,
            page = 98,
            savedDate = LocalDate.of(2026, 11, 12),
        ),
    ),
    finishedBookCount = 12,
    quoteCount = 48,
    recentQuotes = listOf(
        HomeQuote(
            id = "first",
            text = "가장 중요한 것은\n눈에 보이지 않아.",
            bookTitle = "어린 왕자",
            author = "앙투안 드 생텍쥐페리",
            coverColor = null,
            page = 92,
            savedDate = LocalDate.of(2026, 12, 18),
        ),
        HomeQuote(
            id = "second",
            text = "그는 오래도록\n창밖을 바라보았다.",
            bookTitle = "어린 왕자",
            author = "앙투안 드 생텍쥐페리",
            coverColor = null,
            page = 92,
            savedDate = LocalDate.of(2026, 12, 17),
        ),
    ),
)
