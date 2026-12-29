package com.project.inkling.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            InklingTopBar(
                title = stringResource(R.string.settings_title),
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.settings_back),
                        onClick = actions.onBackClick,
                    )
                },
            )
        },
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
        ),
    ) { innerPadding ->
        if (uiState is SettingsUiState.Content) {
            SettingsContent(uiState, actions, innerPadding)
        }
    }
}

@Composable
private fun SettingsContent(
    content: SettingsUiState.Content,
    actions: SettingsActions,
    innerPadding: PaddingValues,
) {
    val spacing = InklingTheme.spacing
    val layoutDirection = LocalLayoutDirection.current
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                )
                .verticalScroll(rememberScrollState())
                // 아래 시스템 영역은 스크롤 안에 두어 내용이 그 뒤로 지나가게 한다.
                .padding(bottom = innerPadding.calculateBottomPadding())
                .inklingContentWidth()
                .padding(horizontal = spacing.space20)
                .padding(top = spacing.space8, bottom = spacing.space24),
            verticalArrangement = Arrangement.spacedBy(spacing.space24),
        ) {
            SettingsSummaryCard(
                finishedBookCount = content.finishedBookCount,
                quoteCount = content.quoteCount,
                monthlyQuoteCount = content.monthlyQuoteCount,
            )
            NotificationSection(content, actions)
            DisplaySection(content.quoteFont, actions)
            AppInfoSection(content.appVersion, actions)
            RecordsSection(content.quoteCount, actions)
        }

        InklingToastHost(
            toast = content.toast?.let { toast ->
                InklingToastMessage(
                    id = toast.id,
                    text = stringResource(
                        toast.message.textId,
                        *toast.message.arguments.toTypedArray(),
                    ),
                )
            },
            onAction = {},
            onDismiss = { toast -> actions.onToastDismiss(toast.id) },
            contentPadding = innerPadding,
        )
    }

    content.deleteDialog?.let { dialog -> DeleteRecordsConfirmDialog(dialog, actions) }

    content.backupDialog?.let { dialog -> BackupConfirmDialog(dialog, actions) }

    content.timePickerTime?.let { time ->
        NotificationTimeSheet(
            time = time,
            onTimeChange = actions.onPickerTimeChange,
            onConfirm = actions.onPickerTimeConfirm,
            onDismissRequest = actions.onTimePickerDismiss,
        )
    }

    if (content.isQuoteFontSheetOpen) {
        QuoteFontSheet(
            selectedFont = content.quoteFont,
            onFontSelected = actions.onQuoteFontSelected,
            onDismissRequest = actions.onQuoteFontSheetDismiss,
        )
    }
}

@Composable
private fun DeleteRecordsConfirmDialog(dialog: DeleteRecordsDialog, actions: SettingsActions) {
    InklingDialog(
        title = stringResource(R.string.settings_delete_dialog_title),
        description = stringResource(
            R.string.settings_delete_dialog_description,
            dialog.quoteCount.toString(),
        ),
        confirmAction = InklingButtonAction(
            text = stringResource(R.string.settings_delete_dialog_confirm),
            onClick = actions.onDeleteRecordsConfirm,
            enabled = !dialog.isClearing,
        ),
        dismissAction = InklingButtonAction(
            text = stringResource(R.string.settings_delete_dialog_cancel),
            onClick = actions.onDeleteRecordsDismiss,
            enabled = !dialog.isClearing,
        ),
        onDismissRequest = actions.onDeleteRecordsDismiss,
        isDestructive = true,
    )
}
