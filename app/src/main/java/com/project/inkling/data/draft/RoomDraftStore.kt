package com.project.inkling.data.draft

import com.project.inkling.domain.CurrentTime
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** @param coroutineScope 화면이 사라진 뒤에도 쓰기를 끝내도록 앱과 수명이 같아야 한다. */
class RoomDraftStore(
    private val draftDao: DraftDao,
    private val currentTime: CurrentTime,
    coroutineScope: CoroutineScope,
) : DraftStore {
    private val json = Json { ignoreUnknownKeys = true }

    // 아래 상태를 바꾸는 일과 작업을 줄에 넣는 일을 한 번에 해야 순서가 어긋나지 않는다.
    private val lock = Any()
    private val operations = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private var lastSessionId = 0L

    // 뒤에 있을수록 나중에 연 화면이다.
    private val liveSessions = mutableMapOf<String, List<Session<*>>>()

    // 남은 내용을 마지막으로 쓴 화면. 이번 실행에서 쓴 적이 없으면 없다.
    private val writerIds = mutableMapOf<String, Long>()

    init {
        coroutineScope.launch {
            for (operation in operations) operation()
        }
    }

    override fun <T : Draft> open(key: DraftKey<T>): DraftSession<T> = synchronized(lock) {
        Session(++lastSessionId, key).also { session ->
            liveSessions[key.value] = liveSessions[key.value].orEmpty() + session
        }
    }

    override suspend fun <T : Draft> read(key: DraftKey<T>): T? {
        val storedDraft = synchronized(lock) {
            if (key.value in liveSessions) return null
            submit(onFailure = null) { findDraft(key) }
        }
        return storedDraft.await()
    }

    override suspend fun delete(key: DraftKey<*>) {
        val deletion = synchronized(lock) {
            if (key.value in liveSessions) return
            submit(onFailure = Unit) { draftDao.delete(key.value) }
        }
        deletion.await()
    }

    override suspend fun cleanUp(isBookMissing: suspend (bookId: String) -> Boolean) {
        val cutoff = currentTime.now().minus(KEEP_DURATION).toEpochMilli()
        val bookIds = synchronized(lock) {
            val liveKeys = liveSessions.keys.toList()
            submit(onFailure = emptyList()) {
                draftDao.deleteOlderThan(cutoff, liveKeys)
                draftDao.findBookIds()
            }
        }
        // 책 조회가 오래 걸려도 다른 화면의 저장이 밀리지 않도록 줄 밖에서 확인한다.
        val missingBookIds = bookIds.await().filter { bookId -> isBookMissing(bookId) }
        val deletion = synchronized(lock) {
            val liveKeys = liveSessions.keys.toList()
            submit(onFailure = Unit) {
                missingBookIds.forEach { bookId -> draftDao.deleteByBook(bookId, liveKeys) }
            }
        }
        deletion.await()
    }

    override suspend fun clearAll(): Boolean {
        val deletion = synchronized(lock) {
            liveSessions.values.flatten().forEach { session -> session.isLive = false }
            liveSessions.clear()
            writerIds.clear()
            submit(onFailure = false) {
                draftDao.deleteAll()
                true
            }
        }
        return deletion.await()
    }

    private suspend fun <T : Draft> findDraft(key: DraftKey<T>): T? {
        val entity = draftDao.find(key.value) ?: return null
        val draft = if (isExpired(entity)) null else decode(key, entity)
        if (draft == null) draftDao.delete(key.value)
        return draft
    }

    private fun isExpired(entity: DraftEntity): Boolean =
        entity.updatedAt < currentTime.now().minus(KEEP_DURATION).toEpochMilli()

    private fun <T : Draft> decode(key: DraftKey<T>, entity: DraftEntity): T? {
        if (entity.formatVersion != FORMAT_VERSION) return null
        return try {
            json.decodeFromString(key.serializer, entity.content).takeIf { it.isIntact }
        } catch (_: IllegalArgumentException) {
            // 예외 메시지에 작성 중인 글이 들어 있어 밖으로 넘기지 않는다.
            null
        }
    }

    // [lock]을 잡고 부른다.
    private fun <R> submit(onFailure: R, operation: suspend () -> R): Deferred<R> {
        val outcome = CompletableDeferred<R>()
        operations.trySend {
            outcome.complete(
                try {
                    operation()
                } catch (_: Exception) {
                    // 앱이 멈춰 취소된 것만 넘긴다. DB가 닫혀 생긴 취소 예외로 줄이 끊기면 안 된다.
                    currentCoroutineContext().ensureActive()
                    onFailure
                },
            )
        }
        return outcome
    }

    // 저장할 내용이 있는 화면 가운데 가장 나중에 연 화면. [lock]을 잡고 부른다.
    private fun newestWritten(key: DraftKey<*>): Session<*>? =
        liveSessions[key.value]?.lastOrNull { session -> session.hasDraft }

    private inner class Session<T : Draft>(
        private val id: Long,
        private val key: DraftKey<T>,
    ) : DraftSession<T> {
        var isLive = true
        private var latestDraft: T? = null
        private var needsWrite = true

        // 남은 내용을 읽었거나 덮어썼다. 읽지 못한 내용은 없는 것으로 보고 지우지 않는다.
        private var knowsStoredDraft = false

        val hasDraft: Boolean get() = latestDraft != null

        override suspend fun read(isOwn: ((T) -> Boolean)?): T? {
            val storedDraft = synchronized(lock) {
                val isOnlyScreen = liveSessions[key.value]?.size == 1
                if (!isLive || (isOwn == null && !isOnlyScreen)) return null
                submit(onFailure = null) {
                    val draft = findDraft(key)
                    if (draft != null && isOwn?.invoke(draft) == false) {
                        null
                    } else {
                        synchronized(lock) { knowsStoredDraft = true }
                        draft
                    }
                }
            }
            return storedDraft.await()?.also { draft ->
                synchronized(lock) {
                    // 고치지 않고 다시 저장해 보관 기간을 늘리지 않는다.
                    if (isLive && needsWrite && latestDraft == null) {
                        latestDraft = draft
                        needsWrite = false
                        writerIds[key.value] = id
                    }
                }
            }
        }

        override fun save(draft: T?) = synchronized(lock) {
            if (isLive && (needsWrite || draft != latestDraft)) {
                latestDraft = draft
                needsWrite = true
                val newestWritten = newestWritten(key)
                if (newestWritten == null) deleteEmptied() else newestWritten.writeIfNeeded()
            }
        }

        override fun discard() = synchronized(lock) {
            val isNewest = liveSessions[key.value]?.lastOrNull() === this
            close()
            if (isNewest || writerIds[key.value] == id) {
                val remaining = newestWritten(key)
                if (remaining == null) {
                    writerIds.remove(key.value)
                    submit(onFailure = Unit) { draftDao.delete(key.value) }
                } else {
                    remaining.writeIfNeeded()
                }
            }
        }

        override fun release() = synchronized(lock) { close() }

        private fun close() {
            if (!isLive) return
            isLive = false
            latestDraft = null
            val remaining = liveSessions[key.value].orEmpty() - this
            if (remaining.isEmpty()) {
                liveSessions.remove(key.value)
            } else {
                liveSessions[key.value] = remaining
            }
        }

        // 다른 화면이 덮어썼거나 아직 쓰지 않은 내용만 쓴다.
        private fun writeIfNeeded() {
            val draft = latestDraft ?: return
            if (!needsWrite && writerIds[key.value] == id) return
            val updatedAt = currentTime.now().toEpochMilli()
            submitWrite {
                draftDao.upsert(encode(draft, updatedAt))
                synchronized(lock) { knowsStoredDraft = true }
            }
        }

        private fun deleteEmptied() = submitWrite {
            // 앞서 줄에 넣은 읽기와 쓰기가 끝난 뒤에 판단한다.
            if (synchronized(lock) { knowsStoredDraft }) draftDao.delete(key.value)
        }

        private fun submitWrite(write: suspend () -> Unit) {
            needsWrite = false
            writerIds[key.value] = id
            submit(onFailure = Unit) {
                var isWritten = false
                try {
                    write()
                    isWritten = true
                } finally {
                    // 쓰지 못했으면 같은 내용이라도 다음에 다시 쓴다.
                    if (!isWritten) synchronized(lock) { needsWrite = true }
                }
            }
        }

        private fun encode(draft: T, updatedAt: Long) = DraftEntity(
            key = key.value,
            formatVersion = FORMAT_VERSION,
            content = json.encodeToString(key.serializer, draft),
            bookId = draft.requiredBookId,
            updatedAt = updatedAt,
        )
    }

    private companion object {
        const val FORMAT_VERSION = 1
        val KEEP_DURATION: Duration = Duration.ofDays(30)
    }
}
