package com.project.inkling.notification

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.window.SplashScreen
import androidx.core.app.NotificationCompat
import com.project.inkling.MainActivity
import com.project.inkling.R
import com.project.inkling.domain.QuoteWithBook
import com.project.inkling.ui.format.quoteSourceText
import com.project.inkling.widget.EXTRA_QUOTE_ID

internal const val DAILY_QUOTE_CHANNEL_ID = "daily_quote"

/** 채널은 처음 보낼 때 만들므로 아직 없으면 막히지 않은 것이다. */
internal fun Context.isChannelBlocked(channelId: String): Boolean =
    getSystemService(NotificationManager::class.java)
        .getNotificationChannel(channelId)
        ?.importance == NotificationManager.IMPORTANCE_NONE

// 앱의 알림 권한과 채널이 모두 열려 있는지 읽는다.
internal fun Context.canPostNotifications(channelId: String): Boolean =
    getSystemService(NotificationManager::class.java).areNotificationsEnabled() &&
        !isChannelBlocked(channelId)

internal class AndroidDailyNotificationPublisher(
    private val context: Context,
) : DailyNotificationPublisher {
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    override fun canPublish(): Boolean = context.canPostNotifications(DAILY_QUOTE_CHANNEL_ID)

    override fun publish(dailyQuote: QuoteWithBook) {
        notificationManager.createNotificationChannel(
            NotificationChannel(
                DAILY_QUOTE_CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_description)
            },
        )
        notificationManager.notify(DAILY_QUOTE_NOTIFICATION_ID, buildNotification(dailyQuote))
    }

    internal fun buildNotification(dailyQuote: QuoteWithBook): Notification {
        val (quote, book) = dailyQuote
        // 잠금 화면에서 내용을 숨기도록 한 기기에는 문장 대신 도착했다는 것만 보인다.
        val publicVersion = NotificationCompat.Builder(context, DAILY_QUOTE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_quote)
            .setContentTitle(context.getString(R.string.notification_public_text))
            .build()
        return NotificationCompat.Builder(context, DAILY_QUOTE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_quote)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(quote.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(quote.text))
            .setSubText(quoteSourceText(context.resources, book.title, book.author))
            .setContentIntent(openQuoteIntent(quote.id))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .build()
    }

    // 위젯과 같은 extra로 열어 MainActivity가 문장 상세로 보낸다.
    internal fun openQuoteIntent(quoteId: String): PendingIntent = PendingIntent.getActivity(
        context,
        OPEN_QUOTE_REQUEST_CODE,
        Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_QUOTE_ID, quoteId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        // 알림에서 켜면 시스템이 로고 없는 스플래시를 고르므로 로고가 있는 것을 지정한다.
        ActivityOptions.makeBasic()
            .setSplashScreenStyle(SplashScreen.SPLASH_SCREEN_STYLE_ICON)
            .toBundle(),
    )

    private companion object {
        const val DAILY_QUOTE_NOTIFICATION_ID = 1
        const val OPEN_QUOTE_REQUEST_CODE = 2
    }
}
