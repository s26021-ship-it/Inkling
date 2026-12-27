package com.project.inkling.data.repository

import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.db.truncateWal
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 문장 삭제, 되돌리기, 확정을 부른 순서대로 하나씩 실행한다. 앞 확정이 다음 삭제보다 늦으면
 * 되돌렸을 때 오늘의 문장이 달라진다.
 * 순서는 언제나 [inOrder] 다음 트랜잭션이다. [inOrder] 안에서 다른 확정이 끝나기를 기다리면 멈춘다.
 */
class QuoteDeletions(
    private val database: InklingDatabase,
    private val applicationScope: CoroutineScope,
) {
    private val quoteDao = database.quoteDao()

    // 기다린 순서대로 열린다.
    private val mutex = Mutex()
    private val lastDeletionId = AtomicLong()
    private val purgeJobs = ConcurrentHashMap<Long, Job>()

    internal suspend fun <T> inOrder(action: suspend () -> T): T = mutex.withLock { action() }

    // [inOrder]와 같고, 부른 화면이 사라져도 끝까지 실행한다.
    internal suspend fun <T> inOrderToTheEnd(action: suspend () -> T): T {
        return applicationScope
            .async(start = CoroutineStart.UNDISPATCHED) { inOrder(action) }
            .await()
    }

    // [inOrderToTheEnd]로 지우고, 끝나면 지운 글을 파일에서도 없앤다.
    internal suspend fun <T> eraseInOrder(action: suspend () -> T): T {
        return applicationScope
            .async(start = CoroutineStart.UNDISPATCHED) {
                inOrder(action).also { eraseFromWal() }
            }
            .await()
    }

    // 삭제 시각을 번호로도 쓴다. 같은 시각에 다시 지우거나 시계가 뒤로 가도 앞 번호와 겹치지 않는다.
    internal fun createDeletionId(now: Instant): Long {
        return lastDeletionId.updateAndGet { lastId -> maxOf(now.toEpochMilli(), lastId + 1) }
    }

    internal fun schedulePurge(quoteId: String, deletionId: Long, delayDuration: Duration) {
        val purgeJob = applicationScope.launch(start = CoroutineStart.LAZY) {
            delay(delayDuration)
            // 지운 직후 취소되어 파일 비우기를 건너뛰지 않게 한다. 늦게 실행돼도 번호가 다르면 지우지 않는다.
            withContext(NonCancellable) {
                val isPurged = inOrder { purge(quoteId, deletionId) }
                if (isPurged) eraseFromWal()
            }
        }
        purgeJobs[deletionId] = purgeJob
        purgeJob.invokeOnCompletion { purgeJobs.remove(deletionId) }
        purgeJob.start()
    }

    internal fun cancelPurges(deletionIds: Collection<Long>) {
        deletionIds.forEach { deletionId -> purgeJobs.remove(deletionId)?.cancel() }
    }

    // 돌아오기 전에 차례를 잡으므로 뒤이어 부른 삭제나 되돌리기는 이 확정 뒤에 실행된다.
    internal fun confirm(quoteId: String, deletionId: Long) {
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val isPurged = inOrder {
                purge(quoteId, deletionId).also { cancelPurges(listOf(deletionId)) }
            }
            if (isPurged) eraseFromWal()
        }
    }

    // 못 지워도 문장은 숨어 있고 다음에 DB를 열 때 지워지므로 앱을 멈추지 않는다.
    private suspend fun purge(quoteId: String, deletionId: Long): Boolean {
        return try {
            quoteDao.purge(quoteId, deletionId) > 0
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logFailure(exception)
            false
        }
    }

    // 읽는 중인 연결을 기다릴 수 있어 [inOrder] 밖에서 부른다. 다음 되돌리기나 삭제를 막지 않는다.
    // 못 비워도 삭제는 끝났고, 남은 것은 다음에 비울 때 없어진다.
    private suspend fun eraseFromWal() = withContext(Dispatchers.IO) {
        try {
            if (database.isOpen && !database.openHelper.writableDatabase.truncateWal()) {
                logDeletionProblem("checkpoint busy")
            }
        } catch (exception: Exception) {
            logDeletionProblem("checkpoint failed: ${exception.javaClass.simpleName}")
        }
    }

    internal fun logFailure(exception: Exception) {
        logDeletionProblem("delete failed: ${exception.javaClass.simpleName}")
    }
}
