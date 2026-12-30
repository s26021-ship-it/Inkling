package com.project.inkling.ui.permission

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.notification.DAILY_QUOTE_CHANNEL_ID
import com.project.inkling.notification.canPostNotifications
import com.project.inkling.notification.isChannelBlocked
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** 오늘의 문장 알림을 보낼 수 있는지와 그것을 얻는 방법. 화면에 돌아올 때마다 다시 읽는다. */
interface NotificationPermission {
    val isGranted: Boolean

    /** 권한이 없으면 요청 창을 띄운다. 답을 받으면 [onResult]를 부른다. 답을 받기 전의 요청은 무시한다. */
    fun request()

    /** 기기의 앱 알림 설정을 연다. 채널만 막혔으면 채널 설정을 연다. */
    fun openSettings()
}

/**
 * @param onResult 요청 창이 닫히면 알림을 보낼 수 있는지를 넘긴다.
 * @param opensSettingsWhenBlocked 요청 창이 더는 뜨지 않으면 알림 설정을 연다.
 */
@Composable
fun rememberNotificationPermission(
    onResult: (isGranted: Boolean) -> Unit = {},
    opensSettingsWhenBlocked: Boolean = false,
): NotificationPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var isGranted by remember { mutableStateOf(context.canPostDailyQuote()) }
    var couldAskBefore by rememberSaveable { mutableStateOf(false) }
    val settingsRepository = koinInject<SettingsRepository>()
    val hasShownRationale by remember(settingsRepository) {
        settingsRepository.observeSettings().map { it.isNotificationRationaleSeen }
    }.collectAsState(initial = false)
    val coroutineScope = rememberCoroutineScope()
    // 답을 기다리는 동안 다시 요청하면 거절이 바로 돌아와, 뒤에 허용해도 거절로 남을 수 있다.
    var isRequesting by remember { mutableStateOf(false) }
    val currentOnResult by rememberUpdatedState(onResult)
    // 한 번도 묻지 않았을 때와 요청 창이 막혔을 때는 똑같이 설명할 수 없어, 설명할 수 있었던 적을 남긴다.
    fun canAskAgain(): Boolean {
        val canAsk = activity?.shouldShowRequestPermissionRationale(PERMISSION) == true
        if (canAsk) {
            // 결과를 받고 바로 화면이 닫혀도 저장이 시작되게 한다.
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                settingsRepository.markNotificationRationaleSeen()
            }
        }
        return canAsk
    }
    LifecycleResumeEffect(Unit) {
        isGranted = context.canPostDailyQuote()
        canAskAgain()
        onPauseOrDispose {}
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isPermissionGranted ->
        isRequesting = false
        isGranted = context.canPostDailyQuote()
        val canAskAfter = canAskAgain()
        // 권한이 이미 있거나, 전에는 설명할 수 있었는데 묻기 전과 뒤 모두 못 하면 창이 뜨지 않은 것이다.
        val isDialogUnavailable = isPermissionGranted ||
            (hasShownRationale && !couldAskBefore && !canAskAfter)
        if (!isGranted && opensSettingsWhenBlocked && isDialogUnavailable) {
            context.openNotificationSettings()
        }
        currentOnResult(isGranted)
    }
    return object : NotificationPermission {
        override val isGranted: Boolean = isGranted

        override fun request() {
            if (isRequesting) return
            isRequesting = true
            couldAskBefore = canAskAgain()
            launcher.launch(PERMISSION)
        }

        override fun openSettings() = context.openNotificationSettings()
    }
}

private fun Context.canPostDailyQuote(): Boolean =
    canPostNotifications(DAILY_QUOTE_CHANNEL_ID)

private fun Context.openNotificationSettings() {
    val areAppNotificationsEnabled =
        getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    val intent = if (areAppNotificationsEnabled && isChannelBlocked(DAILY_QUOTE_CHANNEL_ID)) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_CHANNEL_ID, DAILY_QUOTE_CHANNEL_ID)
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // 알림 설정 화면이 없는 기기에서는 할 수 있는 일이 없다.
    }
}

private const val PERMISSION = Manifest.permission.POST_NOTIFICATIONS
