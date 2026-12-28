package com.project.inkling.data.search

import com.project.inkling.domain.BookSearchField
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.CurrentTime
import java.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal data class SearchKey(val field: BookSearchField, val query: String, val page: Int) {
    // 검색어는 로그에 남을 수 있는 문자열에 넣지 않는다.
    override fun toString() = "SearchKey(field=$field, page=$page)"
}

/**
 * 검색 결과를 기기에 잠시 둔다. 읽거나 쓰지 못해도 검색은 그대로 된다.
 *
 * @param eraseFromWal 지운 내용을 WAL 파일에서도 없앤다. 다 비우지 못하면 false다.
 * @param deleteDatabase 캐시를 닫고 파일째 지운다.
 */
internal class SearchCache(
    private val searchPageDao: SearchPageDao,
    private val currentTime: CurrentTime,
    private val eraseFromWal: suspend () -> Boolean,
    private val deleteDatabase: suspend () -> Unit,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val writeLock = Mutex()

    @Volatile
    private var clearCount = 0

    // 요청을 보내기 전에 받아 두었다가 [write]에 넘긴다.
    fun ticket(): Int = clearCount

    suspend fun read(key: SearchKey): LibraryPage? = orNullOnFailure {
        val entity = searchPageDao.find(key.query, key.field.name, key.page)
        if (entity == null || isExpired(entity)) {
            null
        } else {
            json.decodeFromString<StoredPage>(entity.content).toLibraryPage()
        }
    }

    // [ticket]을 받은 뒤에 캐시를 비웠으면 저장하지 않는다.
    suspend fun write(key: SearchKey, page: LibraryPage, ticket: Int) {
        orNullOnFailure {
            writeLock.withLock {
                if (ticket != clearCount) return@withLock
                val now = currentTime.now()
                searchPageDao.store(
                    SearchPageEntity(
                        query = key.query,
                        field = key.field.name,
                        page = key.page,
                        content = json.encodeToString(page.toStoredPage()),
                        isEmpty = page.books.isEmpty(),
                        savedAt = now.toEpochMilli(),
                    ),
                    cutoff = now.minus(KEEP_DURATION).toEpochMilli(),
                    maxQueryCount = MAX_QUERY_COUNT,
                )
            }
        }
    }

    // 검색어도 개인 기록이라 모든 기록을 지울 때 함께 비운다.
    suspend fun clear() {
        writeLock.withLock {
            clearCount++
            val isErased = orNullOnFailure {
                searchPageDao.deleteAll()
                eraseFromWal()
            }
            // 검색어가 남지 않는 것이 먼저다. 앱을 다시 켤 때까지 캐시 없이 검색할 수 있다.
            if (isErased != true) orNullOnFailure { deleteDatabase() }
        }
    }

    private fun isExpired(entity: SearchPageEntity): Boolean {
        val keepDuration = if (entity.isEmpty) EMPTY_KEEP_DURATION else KEEP_DURATION
        val age = currentTime.now().toEpochMilli() - entity.savedAt
        // 기기 시계를 뒤로 돌리면 저장한 때가 미래가 된다.
        return age !in 0 until keepDuration.toMillis()
    }

    private suspend fun <T> orNullOnFailure(action: suspend () -> T?): T? =
        try {
            action()
        } catch (_: CancellationException) {
            // 닫힌 Room도 같은 예외를 던진다. 부른 쪽이 취소된 것이 아니면 실패로 다룬다.
            currentCoroutineContext().ensureActive()
            null
        } catch (_: Exception) {
            null
        }

    private companion object {
        const val MAX_QUERY_COUNT = 200
    }
}

internal val KEEP_DURATION: Duration = Duration.ofHours(24)
internal val EMPTY_KEEP_DURATION: Duration = Duration.ofMinutes(10)

@Serializable
private data class StoredPage(val books: List<StoredBook>, val isLast: Boolean)

@Serializable
private data class StoredBook(
    val title: String,
    val author: String,
    val publisher: String? = null,
    val publishYear: Int? = null,
    val pageCount: Int? = null,
    val isbn13: String? = null,
    val description: String? = null,
    val coverUrl: String? = null,
)

private fun LibraryPage.toStoredPage() = StoredPage(
    books = books.map { book ->
        StoredBook(
            title = book.title,
            author = book.author,
            publisher = book.publisher,
            publishYear = book.publishYear,
            pageCount = book.pageCount,
            isbn13 = book.isbn13,
            description = book.description,
            coverUrl = book.coverUrl,
        )
    },
    isLast = isLast,
)

private fun StoredPage.toLibraryPage() = LibraryPage(
    books = books.map { book ->
        BookSearchResult(
            title = book.title,
            author = book.author,
            publisher = book.publisher,
            publishYear = book.publishYear,
            pageCount = book.pageCount,
            isbn13 = book.isbn13,
            description = book.description,
            coverUrl = book.coverUrl,
        )
    },
    isLast = isLast,
)
