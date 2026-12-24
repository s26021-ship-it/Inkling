package com.project.inkling.ui.settings

import androidx.compose.runtime.Immutable
import com.project.inkling.domain.AppSettings
import java.time.LocalTime

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    @Immutable
    data class Content(
        val finishedBookCount: Int = 0,
        val quoteCount: Int = 0,
        val monthlyQuoteCount: Int = 0,
        val isNotificationEnabled: Boolean = false,
        val notificationTime: LocalTime = AppSettings.DEFAULT_NOTIFICATION_TIME,
        // 기기에서 읽는 값이라 ViewModel이 아니라 Route가 그릴 때 채운다.
        val isNotificationPermitted: Boolean = true,
        val appVersion: String = "",
        val deleteDialog: DeleteRecordsDialog? = null,
        val timePickerTime: LocalTime? = null,
        val toastId: Long? = null,
    ) : SettingsUiState {
        // 기기에서 알림이 꺼져 있으면 저장값이 켬이어도 꺼진 모양이다.
        val isNotificationOn: Boolean
            get() = isNotificationPermitted && isNotificationEnabled
    }
}

@Immutable
data class DeleteRecordsDialog(
    val quoteCount: Int,
    val isClearing: Boolean = false,
)

internal fun SettingsUiState.withDeviceValues(
    isNotificationPermitted: Boolean,
    appVersion: String,
): SettingsUiState = when (this) {
    SettingsUiState.Loading -> this
    is SettingsUiState.Content -> withDeviceValues(isNotificationPermitted, appVersion)
}

internal fun SettingsUiState.Content.withDeviceValues(
    isNotificationPermitted: Boolean,
    appVersion: String,
): SettingsUiState.Content = copy(
    isNotificationPermitted = isNotificationPermitted,
    appVersion = appVersion,
    timePickerTime = timePickerTime.takeIf { isNotificationPermitted },
)
