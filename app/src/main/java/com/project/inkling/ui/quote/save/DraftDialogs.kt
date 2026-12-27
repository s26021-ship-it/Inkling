package com.project.inkling.ui.quote.save

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog

/** 화면을 다시 열었을 때 쓰던 내용을 이어서 쓸지 묻는다. 직접 입력, 직접 등록, 감상이 함께 쓴다. */
@Composable
internal fun DraftRestoreDialog(onContinue: () -> Unit, onStartNew: () -> Unit) {
    InklingDialog(
        title = stringResource(R.string.draft_restore_title),
        description = stringResource(R.string.draft_restore_description),
        confirmAction = InklingButtonAction(
            text = stringResource(R.string.draft_restore_continue),
            onClick = onContinue,
        ),
        dismissAction = InklingButtonAction(
            text = stringResource(R.string.draft_restore_start_new),
            onClick = onStartNew,
        ),
        // 고르기 전에는 닫히지 않는다.
        onDismissRequest = {},
    )
}

/** 앱을 켰을 때 저장하지 않은 문장을 이어서 쓸지 묻는다. */
@Composable
internal fun UnsavedQuoteDialog(onContinue: () -> Unit, onDiscard: () -> Unit) {
    InklingDialog(
        title = stringResource(R.string.draft_unsaved_quote_title),
        description = stringResource(R.string.draft_unsaved_quote_description),
        confirmAction = InklingButtonAction(
            text = stringResource(R.string.draft_restore_continue),
            onClick = onContinue,
        ),
        dismissAction = InklingButtonAction(
            text = stringResource(R.string.draft_unsaved_quote_discard),
            onClick = onDiscard,
        ),
        // 고르기 전에는 닫히지 않는다.
        onDismissRequest = {},
    )
}
