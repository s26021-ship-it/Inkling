package com.project.inkling.data.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** 같은 요청이 진행 중이면 새로 보내지 않고 결과를 함께 쓴다. 기다리는 곳이 모두 사라지면 요청을 끊는다. */
internal class SharedRequests<K : Any, V>(private val applicationScope: CoroutineScope) {
    private val lock = Any()
    private val runningRequests = mutableMapOf<K, Running<V>>()

    /** @param onStopped 기다리는 화면은 살아 있는데 요청이 끊겼을 때의 답. */
    suspend fun await(key: K, onStopped: V, request: suspend () -> V): V {
        val running = synchronized(lock) {
            runningRequests
                .getOrPut(key) {
                    Running(applicationScope.async(start = CoroutineStart.LAZY) { request() })
                }
                .also { it.waiterCount++ }
        }
        return try {
            running.work.await()
        } catch (_: CancellationException) {
            // 부른 쪽이 취소된 것이면 그대로 넘긴다.
            currentCoroutineContext().ensureActive()
            onStopped
        } finally {
            synchronized(lock) {
                running.waiterCount--
                if (running.waiterCount == 0) {
                    runningRequests.remove(key)
                    running.work.cancel()
                }
            }
        }
    }

    private class Running<V>(val work: Deferred<V>) {
        var waiterCount = 0
    }
}
