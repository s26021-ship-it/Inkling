package com.project.inkling.notification

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.QuoteWithBook
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DailyNotificationSyncTest {
    @Test
    fun turningOnBeforeTheTime_schedulesTodayWithoutSending() = runSyncTest {
        moveTo(23, 7, 59)
        turnOnAndSync()

        assertEquals(seoul(23, 8, 0), alarm.scheduledAt)
        assertEquals(0, publisher.published.size)
    }

    @Test
    fun turningOnAtOrAfterTheTime_schedulesTomorrowWithoutSending() = runSyncTest {
        listOf(0, 1).forEach { minute ->
            fixture.settings.setNotificationEnabled(false)
            sync.sync()
            moveTo(23, 8, minute)
            turnOnAndSync()

            assertEquals(seoul(24, 8, 0), alarm.scheduledAt)
        }
        assertEquals(0, publisher.published.size)
    }

    @Test
    fun alarm_sendsOnceAndSchedulesTheNextDay() = runSyncTest {
        scheduleAtSeven()

        moveTo(23, 8, 3)
        sync.sync()
        sync.sync()

        assertEquals(listOf("문장 first"), publisher.published.map { it.quote.text })
        assertEquals(seoul(24, 8, 0), alarm.scheduledAt)
        assertEquals(LocalDate.of(2026, 12, 23), log.read()?.sentDate)

        moveTo(24, 8, 0)
        sync.sync()
        assertEquals(2, publisher.published.size)
    }

    @Test
    fun concurrentSyncs_sendOnce() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        val readStarted = CompletableDeferred<Unit>()
        val finishRead = CompletableDeferred<Unit>()
        quotes.dailyQuote = { source ->
            flow {
                readStarted.complete(Unit)
                finishRead.await()
                emit(source.first())
            }
        }

        val first = testScope.launch { sync.sync() }
        val second = testScope.launch { sync.sync() }
        readStarted.await()
        testScope.runCurrent()
        finishRead.complete(Unit)
        first.join()
        second.join()

        assertEquals(1, publisher.published.size)
    }

    @Test
    fun changingToAPassedTime_startsTomorrow_evenIfTheOldAlarmIsPending() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 5)

        fixture.settings.setNotificationTime(LocalTime.of(7, 30))
        sync.sync()

        assertEquals(0, publisher.published.size)
        assertEquals(seoul(24, 7, 30), alarm.scheduledAt)
    }

    @Test
    fun changingToALaterTime_sendsTodayOnlyIfNotSentYet() = runSyncTest {
        scheduleAtSeven()
        fixture.settings.setNotificationTime(LocalTime.of(9, 0))
        sync.sync()
        assertEquals(seoul(23, 9, 0), alarm.scheduledAt)

        moveTo(23, 9, 0)
        sync.sync()
        fixture.settings.setNotificationTime(LocalTime.of(21, 0))
        sync.sync()

        assertEquals(1, publisher.published.size)
        assertEquals(seoul(24, 21, 0), alarm.scheduledAt)
    }

    @Test
    fun turningOff_cancels_andTurningOnAgainNeverSendsTwiceADay() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        sync.sync()

        fixture.settings.setNotificationEnabled(false)
        sync.sync()
        assertNull(alarm.scheduledAt)
        assertNull(log.read()?.scheduled)

        fixture.settings.setNotificationTime(LocalTime.of(10, 0))
        turnOnAndSync()

        assertEquals(seoul(24, 10, 0), alarm.scheduledAt)
        assertEquals(1, publisher.published.size)
    }

    @Test
    fun restartLaterThatDay_sendsTheMissedOneOnce() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 15, 0)

        restartedSync().sync()
        restartedSync().sync()

        assertEquals(1, publisher.published.size)
        assertEquals(seoul(24, 8, 0), alarm.scheduledAt)
    }

    @Test
    fun restartOnTheNextDay_skipsTheMissedOne() = runSyncTest {
        scheduleAtSeven()
        moveTo(24, 7, 0)

        restartedSync().sync()

        assertEquals(0, publisher.published.size)
        assertEquals(seoul(24, 8, 0), alarm.scheduledAt)
    }

    @Test
    fun alarmArrivingAfterMidnight_isSent_andTheNewDateIsSentToo() = runSyncTest {
        fixture.settings.setNotificationTime(LocalTime.of(23, 55))
        moveTo(23, 12, 0)
        turnOnAndSync()

        moveTo(24, 0, 10)
        sync.sync()
        sync.sync()

        assertEquals(1, publisher.published.size)
        assertEquals(LocalDate.of(2026, 12, 23), log.read()?.sentDate)
        assertEquals(seoul(24, 23, 55), alarm.scheduledAt)

        moveTo(24, 23, 55)
        sync.sync()

        assertEquals(2, publisher.published.size)
        assertEquals(LocalDate.of(2026, 12, 24), log.read()?.sentDate)
    }

    @Test
    fun blocked_leavesNoSentDate_andDoesNotSendLaterThatDay() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        publisher.isAllowed = false
        sync.sync()
        assertEquals(0, quotes.dailyQuoteReadCount)

        publisher.isAllowed = true
        sync.sync()

        assertNothingSentToday()
    }

    @Test
    fun noQuote_leavesNoSentDate_andDoesNotSendLaterThatDay() = runSyncTest(hasQuote = false) {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        sync.sync()

        addQuote()
        sync.sync()

        assertNothingSentToday()
    }

    @Test
    fun quoteOfAnotherDate_isNotSent() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        quotes.dailyQuote = { source ->
            flow {
                val shown = source.first() as DailyQuoteState.Shown
                emit(shown.copy(date = shown.date.plusDays(1)))
            }
        }

        sync.sync()

        assertNothingSentToday()
    }

    @Test
    fun quoteReadFailureOrTimeout_keepsTheNextAlarm() {
        val failures = listOf<Flow<DailyQuoteState>>(
            flow { throw IllegalStateException("문장이 섞인 메시지") },
            flow { awaitCancellation() },
        )
        failures.forEach { failure ->
            runSyncTest {
                scheduleAtSeven()
                moveTo(23, 8, 0)
                quotes.dailyQuote = { failure }

                sync.sync()

                assertNothingSentToday()
            }
        }
    }

    @Test
    fun recordFailure_sendsNothingButKeepsTheNextAlarm() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        store.isWritable = false

        sync.sync()

        assertEquals(0, publisher.published.size)
        assertEquals(seoul(24, 8, 0), alarm.scheduledAt)
    }

    @Test
    fun outOfRangeRecord_isReadAsMissingAndReplaced() {
        val brokenRecords = listOf<(MutablePreferences) -> Unit>(
            { it[intPreferencesKey("scheduled_minute")] = -1 },
            { it[intPreferencesKey("scheduled_minute")] = 1_440 },
            { it[longPreferencesKey("scheduled_date")] = Long.MAX_VALUE },
            { it[longPreferencesKey("sent_date")] = Long.MAX_VALUE },
        )
        brokenRecords.forEach { breakRecord ->
            runSyncTest {
                scheduleAtSeven()
                store.edit { breakRecord(it) }
                alarm.cancel()

                sync.sync()

                assertEquals(seoul(23, 8, 0), alarm.scheduledAt)
                assertEquals(
                    NotificationRecord(
                        ScheduledNotification(LocalDate.of(2026, 12, 23), LocalTime.of(8, 0)),
                    ),
                    log.read(),
                )
            }
        }
    }

    @Test
    fun unreadableRecord_onlySchedules_andKeepsTheSentDate() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        sync.sync()
        val savedPreferences = store.data.first()

        moveTo(24, 8, 0)
        store.readFailure = IOException()
        sync.sync()

        assertEquals(seoul(25, 8, 0), alarm.scheduledAt)
        assertEquals(1, publisher.published.size)
        store.readFailure = null
        assertEquals(savedPreferences, store.data.first())
    }

    @Test
    fun turningOff_cancelsTheAlarmEvenIfTheRecordReadFails() = runSyncTest {
        listOf(IOException(), IllegalStateException()).forEach { failure ->
            store.readFailure = failure
            moveTo(23, 7, 0)
            turnOnAndSync()
            alarm.schedule(seoul(23, 8, 0))

            fixture.settings.setNotificationEnabled(false)
            sync.sync()

            assertNull(alarm.scheduledAt)
        }
    }

    @Test
    fun observer_endsQuietlyWhenSettingsFail() = runSyncTest {
        val settings = object : SettingsRepository by fixture.settings {
            override fun observeSettings(): Flow<AppSettings> = flow {
                throw IllegalStateException("설정 값이 섞인 메시지")
            }
        }
        val uncaught = mutableListOf<Throwable>()
        val scope = CoroutineScope(
            testScope.backgroundScope.coroutineContext +
                SupervisorJob() +
                CoroutineExceptionHandler { _, exception -> uncaught += exception },
        )

        DailyNotificationObserver(settings, sync, scope).start()
        testScope.runCurrent()

        assertTrue(uncaught.isEmpty())
    }

    @Test
    fun cancelledWhileRecording_stillSends() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        val finishWrite = CompletableDeferred<Unit>()
        store.beforeWrite = { finishWrite.await() }

        val caller = testScope.launch(start = CoroutineStart.UNDISPATCHED) { sync.sync() }
        testScope.runCurrent()
        caller.cancel()
        finishWrite.complete(Unit)
        caller.join()

        assertEquals(1, publisher.published.size)
        assertEquals(LocalDate.of(2026, 12, 23), log.read()?.sentDate)
    }

    @Test
    fun callerCancellation_isNotSwallowed() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        quotes.dailyQuote = { flow { awaitCancellation() } }
        var isContinued = false

        val caller = testScope.launch(start = CoroutineStart.UNDISPATCHED) {
            sync.sync()
            isContinued = true
        }
        testScope.runCurrent()
        caller.cancelAndJoin()

        assertFalse(isContinued)
    }

    @Test
    fun clockReturningFrom2030_sendsAgainFromToday() = runSyncTest {
        turnOnAndSync()
        fixture.time.instant = Instant.parse("2029-12-31T23:30:00Z")
        sync.sync()
        fixture.time.instant = Instant.parse("2030-01-01T23:00:00Z")
        sync.sync()
        assertEquals(1, publisher.published.size)

        moveTo(23, 7, 0)
        sync.sync()
        assertEquals(seoul(23, 8, 0), alarm.scheduledAt)

        moveTo(23, 8, 0)
        sync.sync()
        assertEquals(2, publisher.published.size)
    }

    @Test
    fun movingWest_waitsUntilTheDateAfterTheSentOne() = runSyncTest {
        scheduleAtSeven()
        moveTo(23, 8, 0)
        sync.sync()

        fixture.time.currentZone = LOS_ANGELES
        sync.sync()

        assertEquals(1, publisher.published.size)
        assertEquals(
            LocalDate.of(2026, 12, 24).atTime(8, 0).atZone(LOS_ANGELES).toInstant(),
            alarm.scheduledAt,
        )
    }

    @Test
    fun observer_followsSettings_andStopsFollowingAfterStop() = runSyncTest {
        moveTo(23, 7, 0)
        val observer = DailyNotificationObserver(
            fixture.settings,
            sync,
            CoroutineScope(testScope.backgroundScope.coroutineContext),
        )
        observer.start()
        testScope.runCurrent()
        assertNull(alarm.scheduledAt)

        fixture.settings.setNotificationEnabled(true)
        testScope.runCurrent()
        assertEquals(seoul(23, 8, 0), alarm.scheduledAt)

        fixture.settings.setNotificationTime(LocalTime.of(9, 0))
        testScope.runCurrent()
        assertEquals(seoul(23, 9, 0), alarm.scheduledAt)

        val scheduleCount = alarm.scheduleCount
        fixture.settings.markStartScreenSeen()
        testScope.runCurrent()
        assertEquals(scheduleCount, alarm.scheduleCount)

        observer.stop()
        fixture.settings.setNotificationEnabled(false)
        testScope.runCurrent()
        assertEquals(seoul(23, 9, 0), alarm.scheduledAt)
    }

    private fun runSyncTest(
        hasQuote: Boolean = true,
        block: suspend Environment.() -> Unit,
    ) = runTest {
        val environment = Environment(this)
        if (hasQuote) environment.addQuote()
        environment.block()
    }

    private class Environment(val testScope: TestScope) {
        val fixture = RecordTestFixture(testScope.backgroundScope)
        val quotes = ControlledQuoteRepository(fixture.quotes)
        val store = FakePreferencesStore()
        val log = DailyNotificationLog(store)
        val alarm = FakeAlarm()
        val publisher = FakePublisher()
        val sync = restartedSync()

        // 프로세스가 다시 시작된 것처럼 기록만 남기고 새로 만든다.
        fun restartedSync() = DailyNotificationSync(
            fixture.settings, quotes, fixture.time, log, alarm, publisher,
        )

        suspend fun addQuote() {
            fixture.books.addBook(sampleNewBook("book"))
            fixture.quotes.addQuotes("book", listOf(sampleNewQuote("first")))
        }

        fun moveTo(day: Int, hour: Int, minute: Int) {
            fixture.time.instant = seoul(day, hour, minute)
        }

        suspend fun turnOnAndSync() {
            fixture.settings.setNotificationEnabled(true)
            sync.sync()
        }

        suspend fun scheduleAtSeven() {
            moveTo(23, 7, 0)
            turnOnAndSync()
        }

        suspend fun assertNothingSentToday() {
            assertTrue(publisher.published.isEmpty())
            assertEquals(seoul(24, 8, 0), alarm.scheduledAt)
            assertEquals(
                NotificationRecord(
                    ScheduledNotification(LocalDate.of(2026, 12, 24), LocalTime.of(8, 0)),
                ),
                log.read(),
            )
        }
    }

    private class ControlledQuoteRepository(
        private val delegate: QuoteRepository,
    ) : QuoteRepository by delegate {
        var dailyQuoteReadCount = 0
        var dailyQuote: (Flow<DailyQuoteState>) -> Flow<DailyQuoteState> = { it }

        override fun observeDailyQuote(): Flow<DailyQuoteState> {
            dailyQuoteReadCount++
            return dailyQuote(delegate.observeDailyQuote())
        }
    }

    private class FakePreferencesStore : DataStore<Preferences> {
        var isWritable = true
        var beforeWrite: suspend () -> Unit = {}
        var readFailure: Exception? = null
        private val saved = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = flow {
            readFailure?.let { throw it }
            emitAll(saved)
        }

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences {
            beforeWrite()
            if (!isWritable) throw IOException()
            return transform(saved.value).also { saved.value = it }
        }
    }

    private class FakeAlarm : DailyNotificationAlarm {
        var scheduledAt: Instant? = null
        var scheduleCount = 0

        override fun schedule(at: Instant) {
            scheduledAt = at
            scheduleCount++
        }

        override fun cancel() {
            scheduledAt = null
        }
    }

    private class FakePublisher : DailyNotificationPublisher {
        val published = mutableListOf<QuoteWithBook>()
        var isAllowed = true

        override fun canPublish() = isAllowed

        override fun publish(dailyQuote: QuoteWithBook) {
            published += dailyQuote
        }
    }

    private companion object {
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
        val LOS_ANGELES: ZoneId = ZoneId.of("America/Los_Angeles")

        fun seoul(day: Int, hour: Int, minute: Int): Instant =
            LocalDate.of(2026, 12, day).atTime(hour, minute).atZone(SEOUL).toInstant()
    }
}
