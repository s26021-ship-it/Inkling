package com.project.inkling.ui.settings

import com.project.inkling.domain.QuoteFont
import java.time.LocalTime

/** 설정 화면에서 일어나는 일. Preview와 테스트는 필요한 것만 넘긴다. */
data class SettingsActions(
    val onBackClick: () -> Unit = {},
    val onNotificationToggle: (Boolean) -> Unit = {},
    val onOpenNotificationSettings: () -> Unit = {},
    val onRequestNotificationPermission: () -> Unit = onOpenNotificationSettings,
    val onNotificationTimeClick: () -> Unit = {},
    val onPickerTimeChange: (LocalTime) -> Unit = {},
    val onPickerTimeConfirm: () -> Unit = {},
    val onTimePickerDismiss: () -> Unit = {},
    val onQuoteFontClick: () -> Unit = {},
    val onQuoteFontSelected: (QuoteFont) -> Unit = {},
    val onQuoteFontSheetDismiss: () -> Unit = {},
    val onTermsClick: () -> Unit = {},
    val onPrivacyPolicyClick: () -> Unit = {},
    val onCreateBackup: () -> Unit = {},
    val onCreateBackupConfirm: () -> Unit = {},
    val onImportBackup: () -> Unit = {},
    val onImportBackupConfirm: () -> Unit = {},
    val onBackupDialogDismiss: () -> Unit = {},
    val onDeleteRecordsClick: (quoteCount: Int) -> Unit = {},
    val onDeleteRecordsConfirm: () -> Unit = {},
    val onDeleteRecordsDismiss: () -> Unit = {},
    val onToastDismiss: (toastId: Long) -> Unit = {},
)
