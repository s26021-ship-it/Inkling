package com.project.inkling.ui.start

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.R
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.QuoteFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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

    private val _toast = MutableStateFlow<StartToast?>(null)
    val toast: StateFlow<StartToast?> = _toast.asStateFlow()
    private var lastToastId = 0L

    // 시작하기를 누르면 다시 보이지 않게 기록한다.
    fun start() {
        viewModelScope.launch { settingsRepository.markStartScreenSeen() }
    }

    // 약관과 처리방침 주소 없이 빌드하면 준비 중이라고 알린다.
    fun showPreparingToast() = showToast(R.string.settings_preparing)

    fun showNoBrowserToast() = showToast(R.string.settings_no_browser)

    fun dismissToast(toastId: Long) {
        _toast.update { current -> current?.takeUnless { it.id == toastId } }
    }

    private fun showToast(@StringRes message: Int) {
        lastToastId += 1
        _toast.value = StartToast(lastToastId, message)
    }
}

data class StartToast(val id: Long, @param:StringRes val message: Int)
