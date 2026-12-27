package com.project.inkling.ui.navigation

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.DeleteQuoteResult
import com.project.inkling.data.repository.QuoteRepository
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DeletedQuoteNotice(val quoteId: String, val deletionId: Long)

/**
 * 모든 문장 삭제의 되돌리기를 맡는다. 토스트는 화면을 옮겨도 따라간다.
 * 되돌릴 수 있는 시간은 토스트를 어디에 그리든 여기서 한 번만 잰다. 그 시간이 지나거나
 * 토스트가 되돌리기 없이 닫히거나 앱 화면이 사라지면 완전히 지운다.
 */
class DeletedQuoteViewModel(private val quoteRepository: QuoteRepository) : ViewModel() {
    private val _notice = MutableStateFlow<DeletedQuoteNotice?>(null)
    val notice: StateFlow<DeletedQuoteNotice?> = _notice.asStateFlow()

    /** 토스트를 그리는 화면이 바뀌어도 다시 올라오지 않도록 여러 화면이 함께 쓴다. */
    val risenToastId: MutableState<Long?> = mutableStateOf(null)

    private val _skipsToastExit = MutableStateFlow(false)

    /** 토스트를 내려가는 움직임 없이 바로 치울지. 새 토스트와 겹쳐 보이지 않게 한다. */
    val skipsToastExit: StateFlow<Boolean> = _skipsToastExit.asStateFlow()

    private var expiryJob: Job? = null

    // 누른 순서대로 끝까지 실행한다. 이 ViewModel이 끝난 뒤에도 기다리던 삭제를 마쳐야 해서
    // viewModelScope를 쓰지 않고, 마치면 스스로 끝나므로 취소하지 않는다.
    private val operationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val operationOrder = Mutex()

    // 진행 중인 삭제의 되돌리기까지 끝내라고 할 때마다 올린다.
    private var confirmGeneration = 0

    // 문장을 지우고 되돌리기를 맡는다. 앞서 지운 문장은 더 되돌릴 수 없다.
    fun delete(quoteId: String, undoWindow: Duration) {
        // 삭제를 연달아 눌러도 첫 삭제를 되돌릴 수 있게 한다.
        if (_notice.value?.quoteId == quoteId) return
        // 이 문장이 숨은 뒤에 앞 삭제를 확정하면, 오늘의 문장이 이 문장을 건너뛰고 정해진다.
        confirmShown()
        val generation = confirmGeneration
        runInOrder {
            // 기다리는 동안 앞서 누른 삭제가 끝났을 수 있다. 같은 문장이면 그 되돌리기를 남긴다.
            if (_notice.value?.quoteId == quoteId) return@runInOrder
            confirmShown()
            val deleteResult = quoteRepository.deleteQuote(quoteId, undoWindow)
            if (deleteResult is DeleteQuoteResult.Deleted) {
                if (generation == confirmGeneration) {
                    show(quoteId, deleteResult.deletionId, undoWindow)
                } else {
                    quoteRepository.confirmDelete(quoteId, deleteResult.deletionId)
                }
            }
        }
    }

    fun undo(deletionId: Long) {
        val shown = _notice.value?.takeIf { it.deletionId == deletionId } ?: return
        expiryJob?.cancel()
        _notice.value = null
        runInOrder { quoteRepository.restoreQuote(shown.quoteId) }
    }

    fun dismiss(deletionId: Long) {
        if (_notice.value?.deletionId == deletionId) confirmShown()
    }

    override fun onCleared() {
        confirmGeneration += 1
        confirmShown()
    }

    // 되돌리기를 끝내고 토스트도 바로 치운다. 다른 토스트나 화면이 그 자리를 대신할 때 부른다.
    fun confirmPending() {
        confirmGeneration += 1
        _skipsToastExit.value = true
        confirmShown()
    }

    private fun runInOrder(operation: suspend () -> Unit) {
        operationScope.launch {
            operationOrder.withLock { operation() }
        }
    }

    private fun confirmShown() {
        val shown = _notice.value ?: return
        expiryJob?.cancel()
        _notice.value = null
        quoteRepository.confirmDelete(shown.quoteId, shown.deletionId)
    }

    private fun show(quoteId: String, deletionId: Long, undoWindow: Duration) {
        confirmShown()
        _skipsToastExit.value = false
        _notice.value = DeletedQuoteNotice(quoteId, deletionId)
        if (undoWindow.isFinite()) {
            expiryJob = viewModelScope.launch {
                delay(undoWindow)
                confirmShown()
            }
        }
    }
}
