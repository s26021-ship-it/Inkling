package com.project.inkling.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

/** 예약한 시각에 울리는 알람을 받는다. */
class DailyNotificationAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_DAILY_NOTIFICATION) syncInBackground()
    }
}

/** 알람이 지워지거나 시각이 어긋나는 일이 생긴 뒤에 다시 예약한다. */
class DailyNotificationSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in SystemActions) syncInBackground()
    }

    private companion object {
        val SystemActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}

internal const val ACTION_DAILY_NOTIFICATION =
    "com.project.inkling.action.DAILY_NOTIFICATION"

private fun BroadcastReceiver.syncInBackground() {
    val koin = KoinPlatform.getKoin()
    val dailyNotificationSync = koin.get<DailyNotificationSync>()
    val applicationScope = koin.get<CoroutineScope>()
    val pendingResult = goAsync()
    applicationScope.launch {
        try {
            dailyNotificationSync.sync()
        } finally {
            pendingResult.finish()
        }
    }
}
