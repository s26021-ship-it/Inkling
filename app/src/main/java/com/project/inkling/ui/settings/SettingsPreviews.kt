package com.project.inkling.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.project.inkling.R
import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LargeFontSheetPreview
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalTime

// Preview에만 쓰는 견본 값이다.
private val SampleContent = SettingsUiState.Content(
    finishedBookCount = 12,
    quoteCount = 48,
    monthlyQuoteCount = 14,
    isNotificationEnabled = true,
    appVersion = "1.0.0 (견본)",
)

@Composable
private fun SettingsPreview(uiState: SettingsUiState) {
    InklingTheme {
        SettingsScreen(uiState = uiState, actions = SettingsActions())
    }
}

@Preview(name = "로딩", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsLoadingPreview() = SettingsPreview(SettingsUiState.Loading)

@Preview(name = "알림 켬", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsContentPreview() = SettingsPreview(SampleContent)

@Preview(name = "알림 권한 없음", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsPermissionOffPreview() =
    SettingsPreview(SampleContent.copy(isNotificationPermitted = false))

@Preview(name = "삭제 확인", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsDeleteDialogPreview() =
    SettingsPreview(SampleContent.copy(deleteDialog = DeleteRecordsDialog(quoteCount = 48)))

@Preview(name = "지우는 중", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsClearingPreview() = SettingsPreview(
    SampleContent.copy(deleteDialog = DeleteRecordsDialog(quoteCount = 48, isClearing = true)),
)

@Preview(name = "토스트", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsToastPreview() = SettingsPreview(
    SampleContent.copy(
        toast = SettingsToast(id = 1, SettingsMessage(R.string.settings_preparing)),
    ),
)

@Preview(name = "백업 만들기 확인", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsCreateBackupPreview() =
    SettingsPreview(SampleContent.copy(backupDialog = BackupDialog.Create))

@Preview(name = "백업 가져오기 확인", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsImportBackupPreview() = SettingsPreview(
    SampleContent.copy(backupDialog = BackupDialog.Import(bookCount = 12, quoteCount = 48)),
)

@Preview(name = "기록 없음", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun SettingsEmptyPreview() = SettingsPreview(SettingsUiState.Content())

@Preview(name = "큰 숫자와 긴 값, 320dp, 글꼴 200%", widthDp = 320, fontScale = 2f)
@Composable
private fun SettingsLargeValuePreview() = SettingsPreview(
    SampleContent.copy(
        finishedBookCount = 1234,
        quoteCount = 123456,
        monthlyQuoteCount = 1234,
        appVersion = "1.0.0-preview.20261224+build.123456",
    ),
)

@Preview(name = "알림 시간 선택", widthDp = 350)
@LargeFontSheetPreview
@Composable
private fun NotificationTimePreview() {
    InklingTheme {
        NotificationTimeContent(time = LocalTime.of(8, 0), onTimeChange = {}, onConfirm = {})
    }
}

@Preview(name = "문장 글꼴 선택", widthDp = 350)
@LargeFontSheetPreview
@Composable
private fun QuoteFontPreview() {
    InklingTheme {
        QuoteFontContent(selectedFont = QuoteFont.DEFAULT, onFontClick = {})
    }
}
