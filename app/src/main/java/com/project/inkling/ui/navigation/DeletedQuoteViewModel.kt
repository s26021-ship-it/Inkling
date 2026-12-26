package com.project.inkling.ui.navigation

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.QuoteRepository
import kotlin.time.Duration
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DeletedQuoteNotice(val quoteId: String, val deletionId: Long)

/**
 * 문장 상세에서 지웠는데 아래 화면이 되돌리기를 맡지 못할 때 대신 맡는다.
 * 되돌릴 수 있는 시간은 토스트를 어디에 그리든 여기서 한 번만 잰다. 그 시간이 지나거나
 * 토스트가 되돌리기 없이 닫히거나 앱 화면이 사라지면 완전히 지운다.
 */
class DeletedQuoteViewModel(private val quoteRepository: QuoteRepository) : ViewModel() {
    private val _notice = MutableStateFlow<DeletedQuoteNotice?>(null)
    val notice: StateFlow<DeletedQuoteNotice?> = _notice.asStateFlow()

    /** 토스트를 그리는 화면이 바뀌어도 다시 올라오지 않도록 여러 화면이 함께 쓴다. */
    val risenToastId: MutableState<Long?> = mutableStateOf(null)

    private var expiryJob: Job? = null

    fun onQuoteDeleted(quoteId: String, deletionId: Long, undoWindow: Duration) {
        confirmPending()
        _notice.value = DeletedQuoteNotice(quoteId, deletionId)
        if (undoWindow.isFinite()) {
            expiryJob = viewModelScope.launch {
                delay(undoWindow)
                confirmPending()
            }
        }
    }

    fun undo(deletionId: Long) {
        val shown = _notice.value?.takeIf { it.deletionId == deletionId } ?: return
        expiryJob?.cancel()
        _notice.value = null
        viewModelScope.launch { quoteRepository.restoreQuote(shown.quoteId) }
    }

    fun dismiss(deletionId: Long) {
        if (_notice.value?.deletionId == deletionId) confirmPending()
    }

    override fun onCleared() = confirmPending()

    private fun confirmPending() {
        val shown = _notice.value ?: return
        expiryJob?.cancel()
        _notice.value = null
        quoteRepository.confirmDelete(shown.quoteId, shown.deletionId)
    }
}
