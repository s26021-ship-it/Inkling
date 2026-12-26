package com.project.inkling.notification

import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.QuoteWithBook
import java.time.Instant
import java.time.LocalDate
import java.util.logging.Logger
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** 다음 알림 하나만 예약하는 알람. */
internal interface DailyNotificationAlarm {
    fun schedule(at: Instant)

    fun cancel()
}

internal interface DailyNotificationPublisher {
    // 권한이 있고 알림과 채널이 막히지 않았는지 읽는다.
    fun canPublish(): Boolean

    fun publish(dailyQuote: QuoteWithBook)
}

/**
 * 예약을 지금 설정과 시각에 맞추고, 보낼 때가 됐으면 오늘의 문장을 보낸다.
 * 앱을 켤 때, 설정이 바뀔 때, 알람이 울릴 때, 기기가 다시 켜질 때 모두 [sync]만 부른다.
 */
internal class DailyNotificationSync(
    private val settingsRepository: SettingsRepository,
    private val quoteRepository: QuoteRepository,
    private val currentTime: CurrentTime,
    private val log: DailyNotificationLog,
    private val alarm: DailyNotificationAlarm,
    private val publisher: DailyNotificationPublisher,
) {
    private val mutex = Mutex()

    // 부르는 쪽의 scope에 예외 처리기가 없어, 취소가 아닌 실패는 여기서 끝낸다.
    suspend fun sync() {
        try {
            withTimeoutOrNull(SYNC_TIMEOUT) {
                mutex.withLock { syncLocked() }
            } ?: logger.warning("sync passed its time limit")
        } catch (exception: Exception) {
            currentCoroutineContext().ensureActive()
            logNotificationFailure(exception)
        }
    }

    private suspend fun syncLocked() {
        val settings = settingsRepository.observeSettings().first()
        if (!settings.isNotificationEnabled) {
            alarm.cancel()
            log.read()?.let { record -> log.write(record.copy(scheduled = null)) }
            return
        }
        val record = log.read()
        val zone = currentTime.zone()
        val plan = planDailyNotification(
            time = settings.notificationTime,
            record = record ?: NotificationRecord(),
            now = currentTime.now(),
            zone = zone,
        )
        // 뒤에서 무엇이 실패해도 다음 날 알림은 오도록 먼저 예약한다.
        alarm.schedule(plan.next.instantAt(zone))
        // 오늘 보냈는지 알 수 없으므로 보내지 않고, 남아 있는 기록도 덮지 않는다.
        if (record == null) return
        val dailyQuote = plan.due
            ?.takeIf { publisher.canPublish() }
            ?.let { readDailyQuote(plan.today) }
        if (plan.due == null || dailyQuote == null) {
            // 보내지 못한 날도 넘겨, 낮에 앱을 열 때 갑자기 뜨지 않게 한다.
            log.write(record.copy(scheduled = plan.next))
            return
        }
        // 보냈다고 남긴 뒤 멈추면 그날 알림이 사라지므로 둘 사이에서는 취소되지 않는다.
        withContext(NonCancellable) {
            val sentRecord = NotificationRecord(scheduled = plan.next, sentDate = plan.due.date)
            // 남기지 못하면 두 번 보낼 수 있어 보내지 않는다.
            if (log.write(sentRecord)) publisher.publish(dailyQuote)
        }
    }

    // 구독하면 오늘의 문장이 정해지므로 보낼 때만 부른다.
    private suspend fun readDailyQuote(today: LocalDate): QuoteWithBook? {
        val dailyQuoteState = try {
            withTimeoutOrNull(QUOTE_TIMEOUT) { quoteRepository.observeDailyQuote().first() }
        } catch (exception: Exception) {
            currentCoroutineContext().ensureActive()
            logNotificationFailure(exception)
            null
        }
        // 읽는 사이 자정이 지났으면 내일의 문장이라 보내지 않는다.
        return (dailyQuoteState as? DailyQuoteState.Shown)
            ?.takeIf { it.date == today }
            ?.quote
    }

    private companion object {
        // 수신기는 약 10초 안에 끝내야 한다. 문장을 못 읽어도 기록할 시간을 남긴다.
        val SYNC_TIMEOUT = 8.seconds
        val QUOTE_TIMEOUT = 5.seconds
    }
}

// 예외 메시지에는 문장이 섞일 수 있어 종류만 남긴다.
internal fun logNotificationFailure(exception: Throwable) {
    logger.warning("failed: ${exception.javaClass.simpleName}")
}

// android.util.Log는 JVM 테스트에서 부를 수 없다. 기기에서는 이것도 logcat에 남는다.
private val logger: Logger = Logger.getLogger("DailyNotification")
