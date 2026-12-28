package com.project.inkling.ui.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.QuoteFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StartViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {
    /** 읽기 전에는 null이다. */
    val isStartScreenSeen: StateFlow<Boolean?> = settingsRepository.observeSettings()
        .map { it.isStartScreenSeen }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** 읽기 전에는 null이다. */
    val quoteFont: StateFlow<QuoteFont?> = settingsRepository.observeSettings()
        .map { it.quoteFont }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _preparingToastId = MutableStateFlow<Long?>(null)
    val preparingToastId: StateFlow<Long?> = _preparingToastId.asStateFlow()
    private var lastToastId = 0L

    // 시작하기를 누르면 다시 보이지 않게 기록한다.
    fun start() {
        viewModelScope.launch { settingsRepository.markStartScreenSeen() }
    }

    // 약관과 처리방침은 주소가 정해지기 전이라 준비 중이라고 알린다.
    fun showPreparingToast() {
        lastToastId += 1
        _preparingToastId.value = lastToastId
    }

    fun dismissToast(toastId: Long) {
        _preparingToastId.compareAndSet(expect = toastId, update = null)
    }
}
