package com.project.inkling.data.search

import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.domain.BookSearchField
import com.project.inkling.domain.BookSearchResult
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 실제 Room 위에서 정리 쿼리와 지운 검색어가 파일에 남지 않는지 본다. 앱의 cache.db와 다른 파일을 쓴다. */
class SearchCacheDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val time = FakeCurrentTime()
    private lateinit var database: SearchCacheDatabase

    @Before
    fun setUp() {
        context.deleteDatabase(TEST_DATABASE)
        database = createDatabase()
    }

    private fun createDatabase() = SearchCacheDatabase.create(context, time, TEST_DATABASE)

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(TEST_DATABASE)
    }

    private fun entity(query: String, savedAt: Long, page: Int = 1) =
        SearchPageEntity(query, "TITLE", page, "content", isEmpty = false, savedAt = savedAt)

    @Test
    fun store_removesOldAndFutureRows_andLimitsQueries() = runBlocking<Unit> {
        val dao = database.searchPageDao()
        listOf(
            entity("오래됨", 10),
            entity("미래", 900),
            entity("하나", 100),
            entity("하나", 110, page = 2),
            entity("둘", 120),
        ).forEach { dao.upsert(it) }

        dao.store(entity("셋", 130), cutoff = 50, maxQueryCount = 2)

        assertNull(dao.find("오래됨", "TITLE", 1))
        assertNull(dao.find("미래", "TITLE", 1))
        assertNull(dao.find("하나", "TITLE", 2))
        assertEquals(entity("둘", 120), dao.find("둘", "TITLE", 1))
        assertEquals(entity("셋", 130), dao.find("셋", "TITLE", 1))
    }

    @Test
    fun clear_leavesNoQueryInTheFiles() = runBlocking<Unit> {
        val cache = createCache(eraseFromWal = database::eraseFromWal)
        val key = SearchKey(BookSearchField.TITLE, SECRET_QUERY, 1)
        val page = LibraryPage(listOf(BookSearchResult("제목", "저자")), isLast = true)
        cache.write(key, page, cache.ticket())
        assertEquals(page, cache.read(key))
        assertTrue(isQueryInFiles())

        cache.clear()

        assertNull(cache.read(key))
        assertFalse(isQueryInFiles())
    }

    @Test
    fun clearThatCannotEmptyTheWal_deletesTheFiles_andTheAppGoesOn() = runBlocking<Unit> {
        val cache = createCache(eraseFromWal = { false })
        val key = SearchKey(BookSearchField.TITLE, SECRET_QUERY, 1)
        val page = LibraryPage(listOf(BookSearchResult("제목", "저자")), isLast = true)
        cache.write(key, page, cache.ticket())

        cache.clear()

        assertFalse(isQueryInFiles())
        assertFalse(context.getDatabasePath(TEST_DATABASE).exists())
        // 닫힌 캐시를 써도 예외가 나가지 않는다.
        assertNull(cache.read(key))
        cache.write(key, page, cache.ticket())
        cache.clear()
        assertFalse(isQueryInFiles())
    }

    @Test
    fun expiredRows_areDeletedOnOpen() = runBlocking<Unit> {
        val now = time.now()
        fun minutesAgo(minutes: Long) = now.minus(Duration.ofMinutes(minutes)).toEpochMilli()
        listOf(
            entity(SECRET_QUERY, minutesAgo(24 * 60)),
            entity("미래", minutesAgo(-1)),
            entity("빈 결과", minutesAgo(10)).copy(isEmpty = true),
            entity("최근", minutesAgo(24 * 60 - 1)),
            entity("최근 빈 결과", minutesAgo(9)).copy(isEmpty = true),
        ).forEach { database.searchPageDao().upsert(it) }
        database.close()

        database = createDatabase()

        val dao = database.searchPageDao()
        listOf(SECRET_QUERY, "미래", "빈 결과").forEach { query ->
            assertNull(query, dao.find(query, "TITLE", 1))
        }
        listOf("최근", "최근 빈 결과").forEach { query ->
            assertNotNull(query, dao.find(query, "TITLE", 1))
        }
        assertFalse(isQueryInFiles())
    }

    private fun createCache(eraseFromWal: suspend () -> Boolean) = SearchCache(
        searchPageDao = database.searchPageDao(),
        currentTime = time,
        eraseFromWal = eraseFromWal,
        deleteDatabase = { database.closeAndDelete(context) },
    )

    private fun isQueryInFiles(): Boolean {
        val directory = checkNotNull(context.getDatabasePath(TEST_DATABASE).parentFile)
        return directory.listFiles().orEmpty()
            .filter { it.name.startsWith(TEST_DATABASE) }
            .any { SECRET_QUERY in it.readBytes().toString(Charsets.ISO_8859_1) }
    }

    private companion object {
        const val TEST_DATABASE = "cache-test.db"
        const val SECRET_QUERY = "secret-query-for-test"
    }
}
