package com.project.inkling.ui.bookshelf.review

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ExitConfirmDialogTest {
    @get:Rule
    val rule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun setDialog() {
        rule.setContent {
            InklingTheme {
                ExitConfirmDialog(
                    onExit = { events += "exit" },
                    onKeepWriting = { events += "keep" },
                )
            }
        }
    }

    @Test
    fun keepWriting_takesTheEmphasizedEndPosition() {
        setDialog()

        val keep = rule.onNodeWithText("계속 쓰기").fetchSemanticsNode().boundsInRoot
        val exit = rule.onNodeWithText("나가기").fetchSemanticsNode().boundsInRoot

        assertTrue(keep.left > exit.left)
    }

    @Test
    fun buttonsAndBack_callMatchingActions() {
        setDialog()

        rule.onNodeWithText("계속 쓰기").performClick()
        rule.onNodeWithText("나가기").performClick()
        Espresso.pressBack()
        rule.waitForIdle()

        assertEquals(listOf("keep", "exit", "keep"), events)
    }
}
