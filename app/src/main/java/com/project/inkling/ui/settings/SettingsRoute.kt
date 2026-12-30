package com.project.inkling.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.inkling.data.proxy.proxyEndpoints
import org.koin.androidx.compose.koinViewModel

/**
 * 내 정보 화면. 이동은 콜백으로만 알린다.
 *
 * [isNotificationPermitted]는 기기의 알림 허용 여부다. 이 화면은 권한을 읽거나 요청하지 않으므로
 * 화면을 연결하는 쪽이 넘긴다.
 * [onRecordsImported]는 백업에서 기록을 하나라도 더했을 때 한 번 부른다.
 * [termsUrl]과 [privacyPolicyUrl]이 없으면 준비 중이라고 알린다.
 */
@Composable
fun SettingsRoute(
    onBackClick: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRecordsCleared: () -> Unit,
    modifier: Modifier = Modifier,
    isNotificationPermitted: Boolean = true,
    onRequestNotificationPermission: () -> Unit = onOpenNotificationSettings,
    onRecordsImported: () -> Unit = {},
    termsUrl: String? = proxyEndpoints?.terms?.toString(),
    privacyPolicyUrl: String? = proxyEndpoints?.privacy?.toString(),
    viewModel: SettingsViewModel = koinViewModel(),
    backupViewModel: BackupViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isRecordsCleared by viewModel.isRecordsCleared.collectAsStateWithLifecycle()
    val currentOnRecordsCleared by rememberUpdatedState(onRecordsCleared)
    val backupDialog by backupViewModel.dialog.collectAsStateWithLifecycle()
    val backupOutcome by backupViewModel.outcome.collectAsStateWithLifecycle()
    val currentOnRecordsImported by rememberUpdatedState(onRecordsImported)
    val context = LocalContext.current
    val appVersion = remember(context) { context.appVersionName() }

    LaunchedEffect(isRecordsCleared) {
        if (isRecordsCleared && viewModel.consumeRecordsCleared()) currentOnRecordsCleared()
    }
    LaunchedEffect(backupOutcome) {
        val outcome = backupViewModel.consumeOutcome() ?: return@LaunchedEffect
        viewModel.showToast(outcome.message)
        if (outcome.hasNewRecords) currentOnRecordsImported()
    }
    // 시간을 고르던 중에 권한이 없어지면 다시 허용해도 시트가 저절로 열리지 않게 한다.
    LaunchedEffect(isNotificationPermitted) {
        if (!isNotificationPermitted) viewModel.dismissTimePicker()
    }

    val openDocument = { url: String? ->
        when {
            url == null -> viewModel.showPreparingToast()
            !context.openDocument(url) -> viewModel.showNoBrowserToast()
        }
    }

    // 파일을 고르다 앱이 종료돼도 돌아오면 바로 결과를 받도록 화면 내용과 상관없이 등록한다.
    val createLauncher = rememberLauncherForActivityResult(CreateDocument(BACKUP_MIME_TYPE)) {
        backupViewModel.saveTo(it?.toString())
    }
    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) {
        backupViewModel.readFrom(it?.toString())
    }

    SettingsScreen(
        uiState = uiState
            .withDeviceValues(isNotificationPermitted, appVersion)
            .withBackupDialog(backupDialog),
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
            onQuoteFontClick = {
                // 백업 확인 창은 다른 ViewModel에 있어 여기서 살핀다.
                if (backupDialog == null) viewModel.openQuoteFontSheet()
            },
            onQuoteFontSelected = viewModel::selectQuoteFont,
            onQuoteFontSheetDismiss = viewModel::dismissQuoteFontSheet,
            onTermsClick = { openDocument(termsUrl) },
            onPrivacyPolicyClick = { openDocument(privacyPolicyUrl) },
            onCreateBackup = backupViewModel::requestCreate,
            onCreateBackupConfirm = {
                backupViewModel.confirmCreate()?.let { fileName ->
                    createLauncher.launchOr(fileName, backupViewModel::onCreateLaunchFailed)
                }
            },
            onImportBackup = {
                if (backupViewModel.requestImport()) {
                    importLauncher.launchOr(AnyMimeType, backupViewModel::onImportLaunchFailed)
                }
            },
            onImportBackupConfirm = backupViewModel::confirmImport,
            onBackupDialogDismiss = backupViewModel::dismissDialog,
            onDeleteRecordsClick = viewModel::openDeleteDialog,
            onDeleteRecordsConfirm = viewModel::confirmDelete,
            onDeleteRecordsDismiss = viewModel::dismissDeleteDialog,
            onToastDismiss = viewModel::dismissToast,
        ),
        modifier = modifier,
    )
}

private fun <I> ActivityResultLauncher<I>.launchOr(input: I, onNoActivity: () -> Unit) {
    try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
        onNoActivity()
    }
}

private const val BACKUP_MIME_TYPE = "application/json"

// 제공자마다 JSON의 종류를 다르게 적어, 고를 때는 모든 파일을 보여 준다.
private val AnyMimeType = arrayOf("*/*")

private fun Context.appVersionName(): String =
    packageManager
        .getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        .versionName
        .orEmpty()
