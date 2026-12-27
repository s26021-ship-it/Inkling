package com.project.inkling.notification

import android.app.Activity
import android.app.ActivityOptions
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.MainActivity
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.Quote
import com.project.inkling.domain.QuoteWithBook
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.widget.EXTRA_QUOTE_ID
import java.time.Instant
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyNotificationDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val publisher = AndroidDailyNotificationPublisher(context)

    @After
    fun deleteTestChannels() {
        notificationManager.deleteNotificationChannel(OPEN_CHANNEL_ID)
        notificationManager.deleteNotificationChannel(BLOCKED_CHANNEL_ID)
    }

    /** 막은 채널은 지웠다 만들어도 막힌 채라, 앱의 채널 대신 시험용 채널을 쓴다. */
    @Test
    fun onlyABlockedChannel_turnsPostingOff() {
        createChannel(OPEN_CHANNEL_ID, NotificationManager.IMPORTANCE_DEFAULT)
        createChannel(BLOCKED_CHANNEL_ID, NotificationManager.IMPORTANCE_NONE)

        assertFalse(context.isChannelBlocked("missing"))
        assertFalse(context.isChannelBlocked(OPEN_CHANNEL_ID))
        assertTrue(context.isChannelBlocked(BLOCKED_CHANNEL_ID))
        assertEquals(
            notificationManager.areNotificationsEnabled(),
            context.canPostNotifications(OPEN_CHANNEL_ID),
        )
        assertFalse(context.canPostNotifications(BLOCKED_CHANNEL_ID))
    }

    @Test
    fun notification_showsTheQuote_andHidesItInThePublicVersion() {
        val notification = publisher.buildNotification(quoteWithBook)

        assertEquals("오늘의 문장", notification.text(Notification.EXTRA_TITLE))
        assertEquals(QUOTE_TEXT, notification.text(Notification.EXTRA_TEXT))
        assertEquals(QUOTE_TEXT, notification.text(Notification.EXTRA_BIG_TEXT))
        assertEquals("헤르만 헤세, 『데미안』", notification.text(Notification.EXTRA_SUB_TEXT))
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertTrue(notification.flags and Notification.FLAG_AUTO_CANCEL != 0)

        val publicVersion = notification.publicVersion
        assertEquals("오늘의 문장이 도착했어요", publicVersion.text(Notification.EXTRA_TITLE))
        assertEquals(null, publicVersion.text(Notification.EXTRA_TEXT))
        assertEquals(notification.smallIcon.resId, publicVersion.smallIcon.resId)
    }

    @Test
    fun openQuoteIntent_usesTheLatestQuoteId() {
        val firstIntent = publisher.openQuoteIntent("first")
        publisher.openQuoteIntent("second")
        val quoteIds = LinkedBlockingQueue<String>()
        val application = context.applicationContext as Application
        // MainActivity는 onCreate에서 extra를 지우므로 그 전에 읽는다.
        val callbacks = object : EmptyActivityCallbacks() {
            override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity !is MainActivity) return
                quoteIds += activity.intent.getStringExtra(EXTRA_QUOTE_ID).orEmpty()
                activity.finish()
            }
        }
        application.registerActivityLifecycleCallbacks(callbacks)
        try {
            // 대신할 값은 API 36부터 있다.
            @Suppress("DEPRECATION")
            val options = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
            )
            firstIntent.send(options.toBundle())

            assertEquals("second", quoteIds.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS))
        } finally {
            application.unregisterActivityLifecycleCallbacks(callbacks)
        }
    }

    private fun createChannel(id: String, importance: Int) {
        notificationManager.createNotificationChannel(NotificationChannel(id, id, importance))
    }

    private fun Notification.text(key: String): String? = extras.getCharSequence(key)?.toString()

    private open class EmptyActivityCallbacks : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private companion object {
        const val OPEN_CHANNEL_ID = "test_open"
        const val BLOCKED_CHANNEL_ID = "test_blocked"
        const val QUOTE_TEXT = "새는 알에서 나오려고 투쟁한다."
        const val TIMEOUT_SECONDS = 10L
        val savedAt: Instant = Instant.parse("2026-12-23T00:00:00Z")
        val quoteWithBook = QuoteWithBook(
            quote = Quote(
                id = "quote",
                bookId = "book",
                text = QUOTE_TEXT,
                createdAt = savedAt,
                updatedAt = savedAt,
            ),
            book = Book(
                id = "book",
                title = "데미안",
                author = "헤르만 헤세",
                source = BookSource.MANUAL,
                status = ReadingStatus.READING,
                createdAt = savedAt,
                updatedAt = savedAt,
            ),
        )
    }
}
