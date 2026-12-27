package com.project.inkling.notification

import com.project.inkling.data.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** 앱을 켤 때와 알림 켬이나 시간이 바뀔 때 예약을 맞춘다. */
internal class DailyNotificationObserver(
    private val settingsRepository: SettingsRepository,
    private val dailyNotificationSync: DailyNotificationSync,
    private val applicationScope: CoroutineScope,
) {
    private var job: Job? = null

    fun start() {
        job = applicationScope.launch {
            settingsRepository.observeSettings()
                .map { settings -> settings.isNotificationEnabled to settings.notificationTime }
                .distinctUntilChanged()
                // scope에 예외 처리기가 없어 그대로 두면 앱이 죽는다.
                .catch { exception ->
                    if (exception is CancellationException) throw exception
                    logNotificationFailure(exception)
                }
                // 보내는 도중에 설정이 바뀌어도 끊지 않고 차례로 맞춘다.
                .collect { dailyNotificationSync.sync() }
        }
    }

    // Koin을 다시 시작하면 앞의 관찰이 남아 예약을 되돌리지 않게 멈춘다.
    fun stop() {
        job?.cancel()
    }
}
