package com.project.inkling.data.cover

import com.project.inkling.data.search.SharedRequests
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.CurrentTime
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * 프록시의 답을 잠시 메모리에만 둔다. 실패는 두지 않는다. 같은 책은 함께 기다리고,
 * 한꺼번에 보내는 수를 제한한다.
 */
internal class CoverSupplements(
    private val coverProxy: CoverProxy,
    applicationScope: CoroutineScope,
    private val currentTime: CurrentTime,
) {
    private val sharedRequests = SharedRequests<Key, CoverSupplement?>(applicationScope)
    private val urgentRequests = SharedRequests<Key, CoverSupplement?>(applicationScope)
    private val permits = Semaphore(MAX_CONCURRENT_REQUESTS)
    private val lock = Any()
    private val entries = LinkedHashMap<Key, Entry>(16, 0.75f, true)
    private val sendingKeys = mutableSetOf<Key>()
    private var clearCount = 0

    /**
     * 메모리에 있으면 그것을, 없으면 프록시에서 찾는다.
     *
     * @param isUrgent 담는 중이면 true다. 이미 보낸 요청은 함께 기다리고, 아직 보내지 않았으면
     * 목록의 대기 순서를 건너뛰어 바로 보낸다.
     */
    suspend fun find(book: BookSearchResult, isUrgent: Boolean = false): CoverSupplement? {
        val key = Key(book.isbn13, book.title, book.author, book.publisher)
        read(key)?.let { return it }
        val isSending = synchronized(lock) { key in sendingKeys }
        if (isUrgent && !isSending) {
            return urgentRequests.await(key, onStopped = null) {
                send(key, book, ticket = synchronized(lock) { clearCount })
            }
        }
        return sharedRequests.await(key, onStopped = null) {
            val ticket = synchronized(lock) { clearCount }
            permits.withPermit {
                // 차례를 기다리는 동안 비웠으면 검색어를 보내지 않는다.
                if (ticket != synchronized(lock) { clearCount }) null else send(key, book, ticket)
            }
        }
    }

    private suspend fun send(key: Key, book: BookSearchResult, ticket: Int): CoverSupplement? {
        read(key)?.let { return it }
        synchronized(lock) { sendingKeys += key }
        return try {
            coverProxy.find(book)?.also { write(key, it, ticket) }
        } finally {
            synchronized(lock) { sendingKeys -= key }
        }
    }

    // 둘러본 책도 검색 기록이라 모든 기록을 지울 때 함께 비운다.
    fun clear() {
        synchronized(lock) {
            clearCount++
            entries.clear()
        }
    }

    private fun read(key: Key): CoverSupplement? = synchronized(lock) {
        val entry = entries[key] ?: return null
        val age = currentTime.now().toEpochMilli() - entry.savedAt
        if (age !in 0 until KEEP_DURATION.toMillis()) {
            entries.remove(key)
            return null
        }
        entry.supplement
    }

    // [ticket]을 받은 뒤에 비웠으면 저장하지 않는다.
    private fun write(key: Key, supplement: CoverSupplement, ticket: Int) = synchronized(lock) {
        if (ticket != clearCount) return@synchronized
        entries[key] = Entry(supplement, currentTime.now().toEpochMilli())
        if (entries.size > MAX_ENTRIES) entries.remove(entries.keys.first())
    }

    private data class Key(
        val isbn13: String?,
        val title: String,
        val author: String,
        val publisher: String?,
    ) {
        // 검색어가 되는 값은 로그에 남을 수 있는 문자열에 넣지 않는다.
        override fun toString() = "CoverSupplements.Key"
    }

    private class Entry(val supplement: CoverSupplement, val savedAt: Long)

    internal companion object {
        const val MAX_CONCURRENT_REQUESTS = 3
        const val MAX_ENTRIES = 100
        val KEEP_DURATION: Duration = Duration.ofMinutes(10)
    }
}
