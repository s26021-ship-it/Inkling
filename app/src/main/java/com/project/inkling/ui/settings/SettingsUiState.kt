package com.project.inkling.ui.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.QuoteFont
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
        val quoteFont: QuoteFont = QuoteFont.DEFAULT,
        val isQuoteFontSheetOpen: Boolean = false,
        // 백업은 BackupViewModel이 맡아 Route가 그릴 때 채운다.
        val backupDialog: BackupDialog? = null,
        val toast: SettingsToast? = null,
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

/** 화면에 띄울 글. [arguments]는 문구의 `%s` 자리에 차례로 들어간다. */
@Immutable
data class SettingsMessage(
    @param:StringRes val textId: Int,
    val arguments: List<String> = emptyList(),
)

@Immutable
data class SettingsToast(
    val id: Long,
    val message: SettingsMessage,
)

/** 한 번에 하나만 뜨도록, 다른 창이 떠 있으면 닫힌 뒤에 보인다. */
internal fun SettingsUiState.withBackupDialog(dialog: BackupDialog?): SettingsUiState {
    if (this !is SettingsUiState.Content) return this
    val hasOtherWindow = deleteDialog != null || timePickerTime != null || isQuoteFontSheetOpen
    return copy(backupDialog = dialog.takeUnless { hasOtherWindow })
}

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
