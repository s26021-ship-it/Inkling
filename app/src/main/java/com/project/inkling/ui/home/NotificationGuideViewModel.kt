package com.project.inkling.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.AppSettings
import java.time.LocalTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationGuideUiState(
    val notificationTime: LocalTime = AppSettings.DEFAULT_NOTIFICATION_TIME,
    // 저장이 끝나 화면이 시트를 치워도 되는 상태다.
    val isFinished: Boolean = false,
)

class NotificationGuideViewModel(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val isFinished = MutableStateFlow(false)
    private var acceptJob: Job? = null
    private var closeJob: Job? = null

    val uiState: StateFlow<NotificationGuideUiState> = combine(
        settingsRepository.observeSettings(),
        isFinished,
    ) { settings, finished ->
        NotificationGuideUiState(settings.notificationTime, finished)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = NotificationGuideUiState(),
    )

    // 알림 설정만 켠다. 권한은 화면이 요청하고, 예약은 저장된 값을 보는 DailyNotificationObserver가 한다.
    fun onAcceptClick() {
        if (acceptJob != null) return
        acceptJob = viewModelScope.launch { settingsRepository.setNotificationEnabled(true) }
    }

    // 버튼, 닫기, 뒤로 가기 어느 쪽으로 닫아도 안내를 본 것으로 남긴다.
    fun onSheetDismissed() {
        if (closeJob?.isActive == true) return
        closeJob = viewModelScope.launch {
            acceptJob?.join()
            settingsRepository.markNotificationGuideSeen()
            isFinished.update { true }
        }
    }

    fun onFinishHandled() {
        acceptJob = null
        isFinished.update { false }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
