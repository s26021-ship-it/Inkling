package com.project.inkling.ui.settings

import android.view.ViewConfiguration
import androidx.compose.ui.test.junit4.ComposeTestRule

// Figma 화면의 견본 값이다.
internal val SampleSettingsContent = SettingsUiState.Content(
    finishedBookCount = 12,
    quoteCount = 48,
    monthlyQuoteCount = 14,
    isNotificationEnabled = true,
    appVersion = "1.0.0 (견본)",
)

/** 글꼴 시트와 책 선택 시트는 올라온 직후의 탭을 받지 않는다. 시험의 시계는 저절로 가지 않아 그 시간을 넘긴다. */
internal fun ComposeTestRule.passDoubleTapTime() {
    waitForIdle()
    mainClock.advanceTimeBy(ViewConfiguration.getDoubleTapTimeout() + 50L)
}
