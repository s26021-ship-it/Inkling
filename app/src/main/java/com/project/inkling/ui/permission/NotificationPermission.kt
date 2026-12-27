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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.project.inkling.notification.DAILY_QUOTE_CHANNEL_ID
import com.project.inkling.notification.canPostNotifications
import com.project.inkling.notification.isChannelBlocked

/** 오늘의 문장 알림을 보낼 수 있는지와 그것을 얻는 방법. 화면에 돌아올 때마다 다시 읽는다. */
interface NotificationPermission {
    val isGranted: Boolean

    /** 권한이 없으면 요청 창을 띄운다. 답을 받으면 [onResult]를 부른다. */
    fun request()

    /** 기기의 앱 알림 설정을 연다. 채널만 막혔으면 채널 설정을 연다. */
    fun openSettings()
}

/**
 * @param onResult 요청 창이 닫히면 부른다.
 * @param opensSettingsWhenBlocked 요청 창이 더는 뜨지 않으면 알림 설정을 연다.
 */
@Composable
fun rememberNotificationPermission(
    onResult: () -> Unit = {},
    opensSettingsWhenBlocked: Boolean = false,
): NotificationPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var isGranted by remember { mutableStateOf(context.canPostDailyQuote()) }
    var couldAskBefore by rememberSaveable { mutableStateOf(false) }
    val currentOnResult by rememberUpdatedState(onResult)
    LifecycleResumeEffect(Unit) {
        isGranted = context.canPostDailyQuote()
        onPauseOrDispose {}
    }
    fun canAskAgain() =
        activity?.shouldShowRequestPermissionRationale(PERMISSION) == true
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        isGranted = context.canPostDailyQuote()
        // 묻기 전과 뒤 모두 설명할 수 없으면 창이 뜨지 않은 것이다.
        if (!isGranted && opensSettingsWhenBlocked && !couldAskBefore && !canAskAgain()) {
            context.openNotificationSettings()
        }
        currentOnResult()
    }
    return object : NotificationPermission {
        override val isGranted: Boolean = isGranted

        override fun request() {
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
