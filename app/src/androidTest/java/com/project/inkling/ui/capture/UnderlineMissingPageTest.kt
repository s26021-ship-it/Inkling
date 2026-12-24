package com.project.inkling.ui.capture

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UnderlineMissingPageTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun missingPage_asksToRetakeOnce() {
        val viewModel = CaptureTestHost().underlineViewModelWithoutPage()
        var backCount = 0
        var retakeCount = 0

        rule.setContent {
            InklingTheme {
                UnderlineRoute(
                    onBack = { backCount++ },
                    onRetake = { retakeCount++ },
                    onSave = { _, _, _ -> },
                    viewModel = viewModel,
                )
            }
        }
        rule.waitForIdle()

        assertEquals(1, retakeCount)
        assertEquals(0, backCount)
    }
}
