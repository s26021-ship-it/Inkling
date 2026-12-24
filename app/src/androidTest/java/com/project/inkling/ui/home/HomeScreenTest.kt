package com.project.inkling.ui.home

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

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

    private fun show(uiState: HomeUiState) {
        compose.setContent {
            InklingTheme {
                HomeScreen(
                    uiState = uiState,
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
