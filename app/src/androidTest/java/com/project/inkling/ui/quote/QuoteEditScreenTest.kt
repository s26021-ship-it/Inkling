package com.project.inkling.ui.quote

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.project.inkling.ui.quote.edit.QuoteEditSamples
import com.project.inkling.ui.quote.edit.QuoteEditScreen
import com.project.inkling.ui.quote.edit.QuoteEditUiState
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QuoteEditScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun setScreen(uiState: QuoteEditUiState, isSmall: Boolean = false) {
        rule.setContent {
            val screen = @Composable {
                InklingTheme {
                    QuoteEditScreen(
                        uiState = uiState,
                        onBack = { events += "back" },
                        onEditQuoteRequest = { events += "editQuote" },
                        onChooseBook = { events += "choose $it" },
                        onSave = { events += "save" },
                        onKeepEditing = { events += "keep" },
                        onLeave = { events += "leave" },
                    )
                }
            }
            if (isSmall) SmallLargeFontScreen(screen) else screen()
        }
    }

    @Test
    fun blankQuote_disablesSaving() {
        setScreen(QuoteEditSamples.blank)

        rule.onNodeWithText("저장하기").assertIsNotEnabled()
    }

    @Test
    fun leaveDialog_offersKeepingAndLeaving() {
        setScreen(QuoteEditSamples.leaving)

        rule.onNodeWithText("계속 쓰기").performClick()
        rule.onNodeWithText("나가기").performClick()

        assertEquals(listOf("keep", "leave"), events)
    }

    @Test
    fun smallScreenWithLargeFont_keepsBookAndSaveReachable() {
        setScreen(QuoteEditSamples.edit, isSmall = true)

        rule.onNodeWithText("데미안").performScrollTo().performClick()
        rule.onNodeWithText("저장하기").assertIsDisplayed().performClick()

        assertEquals(listOf("choose demian", "save"), events)
    }
}
