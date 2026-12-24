package com.project.inkling.ui.quote

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.quote.detail.QuoteDetailSamples
import com.project.inkling.ui.quote.detail.QuoteDetailScreen
import com.project.inkling.ui.quote.detail.QuoteDetailUiState
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QuoteDetailScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val events = mutableListOf<String>()
    private var uiState by mutableStateOf(QuoteDetailUiState())
    private var clearFocus: () -> Unit = {}

    private fun setScreen(initialState: QuoteDetailUiState, isSmall: Boolean = false) {
        uiState = initialState
        rule.setContent {
            val focusManager = LocalFocusManager.current
            clearFocus = { focusManager.clearFocus() }
            val screen = @Composable { Screen() }
            if (isSmall) SmallLargeFontScreen(screen) else screen()
        }
    }

    @Composable
    private fun Screen() = InklingTheme {
        QuoteDetailScreen(
            uiState = uiState,
            onBack = { events += "back" },
            onMoreClick = { events += "more" },
            onMoreDismiss = { uiState = uiState.copy(isMoreOpen = false) },
            onEditClick = { events += "edit" },
            onShareClick = { events += "share" },
            onCopyClick = { events += "copy" },
            onDeleteClick = { events += "delete" },
            onBookClick = { events += "book $it" },
            onQuoteClick = { events += "quote $it" },
            onThoughtFocusLost = { events += "focusLost" },
            onToastDismiss = {},
        )
    }

    @Test
    fun topBarButtons_haveDescriptionsAnd48dpTargets() {
        setScreen(QuoteDetailSamples.withThought)

        listOf("뒤로", "문장 더보기").forEach { description ->
            rule.onNodeWithContentDescription(description)
                .assertTouchWidthIsEqualTo(48.dp)
                .assertTouchHeightIsEqualTo(48.dp)
                .performClick()
        }

        assertEquals(listOf("back", "more"), events)
    }

    @Test
    fun thoughtMemo_reportsFocusLossOnlyAfterHavingFocus() {
        setScreen(QuoteDetailSamples.withoutThought)
        rule.waitForIdle()
        assertEquals(emptyList<String>(), events)

        rule.onNode(hasSetTextAction()).performScrollTo().performClick()
        rule.runOnIdle { clearFocus() }
        rule.waitForIdle()

        assertEquals(listOf("focusLost"), events)
    }

    @Test
    fun moreSheet_runsOnlyTheChosenActionAfterClosing() {
        setScreen(QuoteDetailSamples.more)

        rule.onNodeWithText("삭제하기").performClick()
        rule.waitForIdle()

        assertEquals(listOf("delete"), events)
        rule.onNodeWithText("삭제하기").assertDoesNotExist()
    }

    @Test
    fun smallScreenWithLargeFont_keepsShareAndOtherQuotesReachable() {
        setScreen(QuoteDetailSamples.withThought, isSmall = true)

        rule.onNodeWithText("문장 공유하기").assertIsDisplayed().performClick()
        rule.onNodeWithText("깨뜨려야 한다.", substring = true).performScrollTo().performClick()

        assertEquals(listOf("share", "quote d1"), events)
    }
}
