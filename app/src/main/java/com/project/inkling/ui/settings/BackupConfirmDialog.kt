package com.project.inkling.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog

@Immutable
sealed interface BackupDialog {
    data object Create : BackupDialog

    data class Import(
        val bookCount: Int,
        val quoteCount: Int,
        val isImporting: Boolean = false,
    ) : BackupDialog
}

@Composable
internal fun BackupConfirmDialog(dialog: BackupDialog, actions: SettingsActions) {
    when (dialog) {
        BackupDialog.Create -> InklingDialog(
            title = stringResource(R.string.backup_create_dialog_title),
            description = stringResource(R.string.backup_create_dialog_description),
            confirmAction = InklingButtonAction(
                text = stringResource(R.string.backup_create_dialog_confirm),
                onClick = actions.onCreateBackupConfirm,
            ),
            dismissAction = InklingButtonAction(
                text = stringResource(R.string.backup_dialog_cancel),
                onClick = actions.onBackupDialogDismiss,
            ),
            onDismissRequest = actions.onBackupDialogDismiss,
        )

        is BackupDialog.Import -> InklingDialog(
            title = stringResource(R.string.backup_import_dialog_title),
            description = stringResource(
                R.string.backup_import_dialog_description,
                dialog.bookCount.toString(),
                dialog.quoteCount.toString(),
            ),
            confirmAction = InklingButtonAction(
                text = stringResource(R.string.backup_import_dialog_confirm),
                onClick = actions.onImportBackupConfirm,
                enabled = !dialog.isImporting,
            ),
            dismissAction = InklingButtonAction(
                text = stringResource(R.string.backup_dialog_cancel),
                onClick = actions.onBackupDialogDismiss,
                enabled = !dialog.isImporting,
            ),
            onDismissRequest = actions.onBackupDialogDismiss,
        )
    }
}
