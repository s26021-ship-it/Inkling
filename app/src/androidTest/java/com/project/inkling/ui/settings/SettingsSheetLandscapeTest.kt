package com.project.inkling.ui.settings

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** 가로 화면처럼 낮은 창에서도 시간 시트의 확인 버튼이 스크롤 없이 보이는지 확인한다. */
class SettingsSheetLandscapeTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun timeSheet_keepsConfirmButtonVisibleInLandscape() {
        var confirmCount = 0
        // 이 Activity만 가로로 요청한다. 다시 만들어져 가로가 된 다음에 그린다.
        rule.runOnUiThread {
            rule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        rule.waitUntil(ROTATION_TIMEOUT_MILLIS) {
            rule.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
        rule.setContent {
            InklingTheme {
                SettingsScreen(
                    uiState = SampleSettingsContent.copy(timePickerTime = LocalTime.of(8, 0)),
                    actions = SettingsActions(onPickerTimeConfirm = { confirmCount++ }),
                )
            }
        }
        // 스크롤하기 전에도 확인 버튼이 보여야 한다.
        rule.onNodeWithText("이 시간으로 바꾸기").assertIsDisplayed()
        rule.onNodeWithContentDescription("5분 줄이기").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("이 시간으로 바꾸기").performClick()

        rule.runOnIdle { assertEquals(1, confirmCount) }
    }

    private companion object {
        const val ROTATION_TIMEOUT_MILLIS = 5_000L
    }
}
