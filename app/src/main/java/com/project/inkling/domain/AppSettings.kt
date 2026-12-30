package com.project.inkling.domain

import java.time.LocalTime

data class AppSettings(
    val isStartScreenSeen: Boolean = false,
    val isNotificationEnabled: Boolean = false,
    val notificationTime: LocalTime = DEFAULT_NOTIFICATION_TIME,
    val isNotificationGuideSeen: Boolean = false,
    val lastSelectedBookId: String? = null,
    val quoteFont: QuoteFont = QuoteFont.DEFAULT,
    val isNotificationRationaleSeen: Boolean = false,
) {
    companion object {
        val DEFAULT_NOTIFICATION_TIME: LocalTime = LocalTime.of(8, 0)
    }
}
