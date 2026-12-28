package com.project.inkling.data.search

import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.domain.BookSearchField
import com.project.inkling.domain.BookSearchResult
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchCacheTest {
    private val dao = FakeSearchPageDao()
    private val time = FakeCurrentTime()
    private var eraseCount = 0
    private var deleteCount = 0
    private var eraseFromWal: suspend () -> Boolean = { true }
    private val cache = SearchCache(
        searchPageDao = dao,
        currentTime = time,
        eraseFromWal = {
            eraseCount++
            eraseFromWal()
        },
        deleteDatabase = { deleteCount++ },
    )
    private val fullPage = LibraryPage(
        books = listOf(
            BookSearchResult(
                title = "페스트",
                author = "알베르 카뮈",
                publisher = "민음사",
                publishYear = 2011,
                pageCount = 300,
                isbn13 = "9788937462672",
                description = "소개",
                coverUrl = "https://nl.go.kr/a.jpg",
            ),
            result("변신"),
        ),
        isLast = false,
    )
    private val emptyPage = LibraryPage(emptyList(), isLast = true)

    private fun key(query: String, page: Int = 1) = SearchKey(BookSearchField.TITLE, query, page)

    @Test
    fun page_isKeptFor24Hours_andEmptyPageFor10Minutes() = runTest {
        cache.write(key("페스트"), fullPage, cache.ticket())
        cache.write(key("없음"), emptyPage, cache.ticket())
        assertEquals(fullPage, cache.read(key("페스트")))
        assertNull(cache.read(key("페스트", page = 2)))
        assertNull(cache.read(SearchKey(BookSearchField.AUTHOR, "페스트", 1)))

        time.advanceBy(10.minutes - 1.seconds)
        assertEquals(emptyPage, cache.read(key("없음")))
        time.advanceBy(1.seconds)
        assertNull(cache.read(key("없음")))

        time.advanceBy(24.hours - 10.minutes - 1.seconds)
        assertEquals(fullPage, cache.read(key("페스트")))
        time.advanceBy(1.seconds)
        assertNull(cache.read(key("페스트")))
    }

    @Test
    fun pageFromTheFuture_isExpired() = runTest {
        cache.write(key("페스트"), fullPage, cache.ticket())
        time.advanceBy((-1).hours)

        assertNull(cache.read(key("페스트")))
    }

    @Test
    fun limit_countsQueriesAndNotPages() = runTest {
        repeat(201) { index ->
            time.advanceBy(1.seconds)
            cache.write(key("검색어 $index"), fullPage, cache.ticket())
            cache.write(key("검색어 $index", page = 2), fullPage, cache.ticket())
        }

        assertEquals(200, dao.rows.map { it.query }.distinct().size)
        assertNull(cache.read(key("검색어 0")))
        assertEquals(fullPage, cache.read(key("검색어 1", page = 2)))
    }

    @Test
    fun lateWriteAfterClear_isDropped() = runTest {
        cache.write(key("앞"), fullPage, cache.ticket())
        val ticket = cache.ticket()

        cache.clear()
        cache.write(key("늦은 답"), fullPage, ticket)

        assertEquals(emptyList<SearchPageEntity>(), dao.rows)
        assertEquals(1, eraseCount)
        assertEquals(0, deleteCount)
        cache.write(key("새 검색"), fullPage, cache.ticket())
        assertEquals(fullPage, cache.read(key("새 검색")))
    }

    @Test
    fun clearThatLeavesTheQuery_deletesTheFiles() = runTest {
        val failures = listOf<() -> Unit>(
            { dao.isFailing = true },
            { eraseFromWal = { false } },
            { eraseFromWal = { throw IllegalStateException() } },
        )
        failures.forEachIndexed { index, fail ->
            dao.isFailing = false
            fail()

            cache.clear()

            assertEquals(index + 1, deleteCount)
        }
    }

    @Test
    fun closedDatabase_isACacheMiss_andClearStillEnds() = runTest {
        // 닫힌 Room은 부른 쪽이 취소되지 않았어도 CancellationException을 던진다.
        val closedCache = SearchCache(
            searchPageDao = StoppedSearchPageDao { throw CancellationException() },
            currentTime = time,
            eraseFromWal = { throw CancellationException() },
            deleteDatabase = {
                deleteCount++
                throw CancellationException()
            },
        )

        assertNull(closedCache.read(key("페스트")))
        closedCache.write(key("페스트"), fullPage, closedCache.ticket())
        closedCache.clear()
        closedCache.clear()

        assertEquals(2, deleteCount)
    }

    @Test
    fun cancelledCaller_isStopped() = runTest {
        val waitingCache = SearchCache(
            searchPageDao = StoppedSearchPageDao { awaitCancellation() },
            currentTime = time,
            eraseFromWal = { true },
            deleteDatabase = { deleteCount++ },
        )
        val actions = listOf<suspend () -> Unit>(
            { waitingCache.read(key("페스트")) },
            { waitingCache.write(key("페스트"), fullPage, waitingCache.ticket()) },
            { waitingCache.clear() },
        )

        actions.forEach { action ->
            var isFinished = false
            val job = launch {
                action()
                isFinished = true
            }
            runCurrent()
            job.cancelAndJoin()
            assertFalse(isFinished)
        }
        assertEquals(0, deleteCount)
    }

    @Test
    fun failedFileDeletion_isNotAnException() = runTest {
        val stuckCache = SearchCache(
            searchPageDao = dao,
            currentTime = time,
            eraseFromWal = { false },
            deleteDatabase = { throw IllegalStateException() },
        )

        // 예외가 나가면 뒤이은 기록 지우기가 멈춘다.
        stuckCache.clear()
    }

    @Test
    fun brokenDatabaseOrContent_isACacheMiss() = runTest {
        cache.write(key("페스트"), fullPage, cache.ticket())
        dao.rows[0] = dao.rows[0].copy(content = "깨진 글")
        assertNull(cache.read(key("페스트")))

        dao.isFailing = true
        assertNull(cache.read(key("페스트")))
        cache.write(key("페스트"), fullPage, cache.ticket())
        cache.clear()
    }

    @Test
    fun queryIsNotInTextsThatMayBeLogged() = runTest {
        cache.write(key("비밀"), fullPage, cache.ticket())

        assertFalse(key("비밀").toString().contains("비밀"))
        assertFalse(dao.rows.single().toString().contains("비밀"))
        assertFalse(dao.rows.single().toString().contains("페스트"))
    }
}

/** 어떤 함수를 불러도 [stop]으로 끝나는 캐시 표. */
private class StoppedSearchPageDao(private val stop: suspend () -> Nothing) : SearchPageDao {
    override suspend fun find(query: String, field: String, page: Int) = stop()

    override suspend fun upsert(entity: SearchPageEntity) = stop()

    override suspend fun deleteOutside(cutoff: Long, now: Long) = stop()

    override suspend fun keepLatestQueries(maxQueryCount: Int) = stop()

    override suspend fun deleteAll() = stop()
}
