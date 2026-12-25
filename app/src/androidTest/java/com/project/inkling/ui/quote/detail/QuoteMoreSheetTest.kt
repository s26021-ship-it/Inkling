package com.project.inkling.ui.quote.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QuoteMoreSheetTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun repeatedDeleteTaps_deleteOnce() {
        var isOpen by mutableStateOf(true)
        val actions = mutableListOf<QuoteMoreAction>()
        rule.setContent {
            InklingTheme {
                if (isOpen) {
                    QuoteMoreSheet(
                        quote = "새는 알에서 나오려고 투쟁한다.",
                        onDismiss = { isOpen = false },
                        onAction = { actions += it },
                    )
                }
            }
        }
        val delete = rule.onNodeWithText(rule.activity.getString(R.string.quote_menu_delete))
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        repeat(6) {
            delete.performTouchInput { click() }
            rule.mainClock.advanceTimeByFrame()
        }
        rule.mainClock.advanceTimeBy(2_000)

        rule.runOnIdle { assertEquals(listOf(QuoteMoreAction.DELETE), actions) }
    }
}
