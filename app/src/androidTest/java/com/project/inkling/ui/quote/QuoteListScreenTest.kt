package com.project.inkling.ui.quote

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.quote.list.QUOTE_LIST_TAG
import com.project.inkling.ui.quote.list.QuoteListSamples
import com.project.inkling.ui.quote.list.QuoteListScreen
import com.project.inkling.ui.quote.list.QuoteListUiState
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QuoteListScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun setScreen(uiState: QuoteListUiState, isSmall: Boolean = false) {
        rule.setContent {
            val screen = @androidx.compose.runtime.Composable {
                InklingTheme {
                    QuoteListScreen(
                        uiState = uiState,
                        onBack = { events += "back" },
                        onSortSelect = { events += "sort $it" },
                        onExpandGroup = { events += "expand $it" },
                        onClearQuery = { events += "clear" },
                        onQuoteClick = { events += "quote $it" },
                        onCaptureClick = { events += "capture" },
                        onToastAction = { events += "undo $it" },
                        onToastDismiss = { events += "dismiss $it" },
                    )
                }
            }
            if (isSmall) SmallLargeFontScreen(screen) else screen()
        }
    }

    @Test
    fun list_showsCountAndExpandsAGroupWithA48dpTarget() {
        setScreen(QuoteListSamples.list)

        rule.onNodeWithText("48개").assertIsDisplayed()
        rule.onNodeWithContentDescription("뒤로")
            .assertTouchWidthIsEqualTo(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
        rule.onNodeWithText("12월 문장 11개 더 보기")
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()

        assertEquals(listOf("expand month-2026-12"), events)
    }

    @Test
    fun deletedToast_offersUndoWithItsId() {
        setScreen(QuoteListSamples.afterDelete)

        rule.onNodeWithText("문장을 삭제했어요").assertIsDisplayed()
        rule.onNodeWithText("되돌리기").performClick()

        assertEquals(listOf("undo 1"), events)
    }

    @Test
    fun empty_offersCapture() {
        setScreen(QuoteListSamples.empty)

        rule.onNodeWithText("아직 모은 문장이 없어요").assertIsDisplayed()
        rule.onNodeWithText("첫 문장 찍기").performClick()

        assertEquals(listOf("capture"), events)
    }

    @Test
    fun noResult_offersClearingTheQuery() {
        setScreen(QuoteListSamples.noResult)

        rule.onNodeWithText("검색어 지우기").performClick()

        assertEquals(listOf("clear"), events)
    }

    @Test
    fun smallScreenWithLargeFont_reachesTheLastQuote() {
        setScreen(QuoteListSamples.list, isSmall = true)

        rule.onNodeWithTag(QUOTE_LIST_TAG)
            .performScrollToNode(hasText("바로 그것을 살아보려 했다.", substring = true))
        rule.onNodeWithText("바로 그것을 살아보려 했다.", substring = true).performClick()

        assertEquals(listOf("quote d3"), events)
    }
}
