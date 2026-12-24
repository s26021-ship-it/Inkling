package com.project.inkling.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.project.inkling.R
import com.project.inkling.ui.component.InklingPrimaryButton
import com.project.inkling.ui.component.InklingSecondaryButton
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.theme.InklingTheme

/** 찍을 수 없거나 글을 읽지 못했을 때의 안내 시트. 버튼의 동작은 시트가 다 내려간 뒤에 실행한다. */
@Composable
internal fun CaptureSheet(type: CaptureSheetType, actions: CaptureActions) {
    var pendingAction by remember(type) { mutableStateOf<(() -> Unit)?>(null) }
    InklingSheet(
        title = stringResource(type.titleRes),
        onDismissRequest = {
            actions.onSheetDismissed()
            pendingAction?.invoke()
        },
        contentSpacing = InklingTheme.spacing.space8,
    ) { close ->
        LightStatusBarIconsInSheet()
        CaptureSheetContent(
            type = type,
            onPrimaryClick = {
                if (type == CaptureSheetType.NO_PERMISSION) pendingAction = actions.onOpenSettings
                close()
            },
            onManualInputClick = {
                pendingAction = actions.onManualInput
                close()
            },
        )
    }
}

@Composable
internal fun ColumnScope.CaptureSheetContent(
    type: CaptureSheetType,
    onPrimaryClick: () -> Unit,
    onManualInputClick: () -> Unit,
) {
    val description = stringResource(type.descriptionRes)
    Text(
        // 글자가 크면 정해 둔 줄바꿈이 어색하게 끊겨 화면 폭에서 줄을 바꾼다.
        text = if (isLargeFontScale()) description.replace('\n', ' ') else description,
        color = InklingTheme.colors.text.secondary,
        style = InklingTheme.typography.bodyMd.breakingAtSpaces(),
    )
    Spacer(Modifier.height(InklingTheme.spacing.space24))
    Column(verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8)) {
        InklingPrimaryButton(
            text = stringResource(type.primaryActionRes),
            onClick = onPrimaryClick,
            modifier = Modifier.fillMaxWidth(),
        )
        InklingSecondaryButton(
            text = stringResource(R.string.capture_manual_input),
            onClick = onManualInputClick,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal val CaptureSheetType.titleRes: Int
    get() = when (this) {
        CaptureSheetType.NO_PERMISSION -> R.string.capture_no_permission_title
        CaptureSheetType.RECOGNITION_FAILED -> R.string.capture_failed_title
    }

private val CaptureSheetType.descriptionRes: Int
    get() = when (this) {
        CaptureSheetType.NO_PERMISSION -> R.string.capture_no_permission_description
        CaptureSheetType.RECOGNITION_FAILED -> R.string.capture_failed_description
    }

private val CaptureSheetType.primaryActionRes: Int
    get() = when (this) {
        CaptureSheetType.NO_PERMISSION -> R.string.capture_open_settings
        CaptureSheetType.RECOGNITION_FAILED -> R.string.capture_retake
    }
