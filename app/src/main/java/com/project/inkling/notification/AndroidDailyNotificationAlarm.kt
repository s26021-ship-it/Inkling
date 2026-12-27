package com.project.inkling.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.Instant

internal class AndroidDailyNotificationAlarm(
    private val context: Context,
) : DailyNotificationAlarm {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    // 몇 분 늦어도 되는 알림이라 정확한 알람 권한을 받지 않는다.
    override fun schedule(at: Instant) {
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            at.toEpochMilli(),
            alarmIntent(),
        )
    }

    override fun cancel() {
        alarmManager.cancel(alarmIntent())
    }

    // 예약과 취소가 같은 알람을 가리키도록 항상 같은 Intent를 만든다.
    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        ALARM_REQUEST_CODE,
        Intent(context, DailyNotificationAlarmReceiver::class.java)
            .setAction(ACTION_DAILY_NOTIFICATION),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val ALARM_REQUEST_CODE = 1
    }
}
