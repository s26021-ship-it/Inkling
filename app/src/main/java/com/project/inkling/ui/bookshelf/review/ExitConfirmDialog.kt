package com.project.inkling.ui.bookshelf.review

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog

/** 쓰던 내용이 있을 때 나갈지 묻는다. 바깥을 누르면 계속 쓴다. */
@Composable
internal fun ExitConfirmDialog(onExit: () -> Unit, onKeepWriting: () -> Unit) {
    InklingDialog(
        title = stringResource(R.string.bookshelf_exit_title),
        description = stringResource(R.string.bookshelf_exit_description),
        confirmAction = InklingButtonAction(
            text = stringResource(R.string.bookshelf_exit_confirm),
            onClick = onExit,
        ),
        dismissAction = InklingButtonAction(
            text = stringResource(R.string.bookshelf_exit_dismiss),
            onClick = onKeepWriting,
        ),
        onDismissRequest = onKeepWriting,
    )
}
