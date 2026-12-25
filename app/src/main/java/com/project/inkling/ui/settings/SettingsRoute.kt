package com.project.inkling.ui.settings

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * 내 정보 화면. 이동은 콜백으로만 알린다.
 *
 * [isNotificationPermitted]는 기기의 알림 허용 여부다. 이 화면은 권한을 읽거나 요청하지 않으므로
 * 화면을 연결하는 쪽이 넘긴다.
 */
@Composable
fun SettingsRoute(
    onBackClick: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onCreateBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRecordsCleared: () -> Unit,
    modifier: Modifier = Modifier,
    isNotificationPermitted: Boolean = true,
    onRequestNotificationPermission: () -> Unit = onOpenNotificationSettings,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isRecordsCleared by viewModel.isRecordsCleared.collectAsStateWithLifecycle()
    val currentOnRecordsCleared by rememberUpdatedState(onRecordsCleared)
    val context = LocalContext.current
    val appVersion = remember(context) { context.appVersionName() }

    LaunchedEffect(isRecordsCleared) {
        if (isRecordsCleared && viewModel.consumeRecordsCleared()) currentOnRecordsCleared()
    }
    // 시간을 고르던 중에 권한이 없어지면 다시 허용해도 시트가 저절로 열리지 않게 한다.
    LaunchedEffect(isNotificationPermitted) {
        if (!isNotificationPermitted) viewModel.dismissTimePicker()
    }

    SettingsScreen(
        uiState = uiState.withDeviceValues(isNotificationPermitted, appVersion),
        actions = SettingsActions(
            onBackClick = onBackClick,
            onNotificationToggle = viewModel::setNotificationEnabled,
            onOpenNotificationSettings = onOpenNotificationSettings,
            // 켜려던 뜻을 먼저 남긴다. 권한이 생기면 그대로 켜진 모양이 된다.
            onRequestNotificationPermission = {
                viewModel.setNotificationEnabled(true)
                onRequestNotificationPermission()
            },
            onNotificationTimeClick = viewModel::openTimePicker,
            onPickerTimeChange = viewModel::selectPickerTime,
            onPickerTimeConfirm = viewModel::confirmPickerTime,
            onTimePickerDismiss = viewModel::dismissTimePicker,
            // 약관과 처리방침 주소(SettingsLinks)가 정해지기 전에는 준비 중이라고만 알린다.
            onTermsClick = viewModel::showPreparingToast,
            onPrivacyPolicyClick = viewModel::showPreparingToast,
            onCreateBackup = onCreateBackup,
            onImportBackup = onImportBackup,
            onDeleteRecordsClick = viewModel::openDeleteDialog,
            onDeleteRecordsConfirm = viewModel::confirmDelete,
            onDeleteRecordsDismiss = viewModel::dismissDeleteDialog,
            onToastDismiss = viewModel::dismissToast,
        ),
        modifier = modifier,
    )
}

private fun Context.appVersionName(): String =
    packageManager
        .getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        .versionName
        .orEmpty()
