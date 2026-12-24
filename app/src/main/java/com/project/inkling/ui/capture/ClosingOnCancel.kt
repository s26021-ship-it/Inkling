package com.project.inkling.ui.capture

import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** 콜백으로 받는 자원을 기다린다. 취소돼 받을 곳이 없으면 닫는다. */
internal suspend fun <T : AutoCloseable> awaitClosingOnCancel(
    start: (onSuccess: (T) -> Unit, onFailure: (Throwable) -> Unit) -> Unit,
): T = suspendCancellableCoroutine { continuation ->
    start(
        { resource -> continuation.resume(resource) { _, undelivered, _ -> undelivered.close() } },
        { failure -> continuation.resumeWithException(failure) },
    )
}
