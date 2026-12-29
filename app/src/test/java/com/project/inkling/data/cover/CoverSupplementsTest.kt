package com.project.inkling.data.cover

import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.domain.BookSearchResult
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoverSupplementsTest {
    private val requests = mutableListOf<String>()
    private val currentTime = FakeCurrentTime()
    private val found = CoverSupplement("https://search1.kakaocdn.net/a", null)
    private var answer: CoverSupplement? = found
    private var running = 0
    private var mostRunning = 0

    private fun TestScope.createSupplements() = CoverSupplements(
        coverProxy = { book ->
            requests += book.title
            mostRunning = maxOf(mostRunning, ++running)
            try {
                delay(100)
            } finally {
                running--
            }
            answer
        },
        applicationScope = backgroundScope,
        currentTime = currentTime,
    )

    private fun book(title: String) = BookSearchResult(title, "저자")

    @Test
    fun answer_isKeptForTenMinutes() = runTest {
        val supplements = createSupplements()

        repeat(2) { assertEquals(found, supplements.find(book("데미안"))) }
        assertEquals(1, requests.size)

        currentTime.advanceBy(10.minutes)
        supplements.find(book("데미안"))
        assertEquals(2, requests.size)
    }

    @Test
    fun booksThatDifferOnlyInPublisher_areAskedSeparately() = runTest {
        val supplements = createSupplements()

        supplements.find(book("1984").copy(publisher = "민음사"))
        supplements.find(book("1984").copy(publisher = "문예출판사"))

        assertEquals(2, requests.size)
    }

    @Test
    fun failure_isNotKept() = runTest {
        answer = null
        val supplements = createSupplements()

        repeat(2) { assertNull(supplements.find(book("데미안"))) }

        assertEquals(2, requests.size)
    }

    @Test
    fun sameBook_isShared_andAtMostThreeRequestsRun() = runTest {
        val supplements = createSupplements()

        List(12) { index -> async { supplements.find(book("책 ${index / 2}")) } }.awaitAll()

        assertEquals(6, requests.size)
        assertEquals(3, mostRunning)
    }

    @Test
    fun oldestAnswer_leavesWhenFull() = runTest {
        val supplements = createSupplements()

        repeat(CoverSupplements.MAX_ENTRIES + 1) { supplements.find(book("책 $it")) }
        requests.clear()
        supplements.find(book("책 1"))
        supplements.find(book("책 0"))

        assertEquals(listOf("책 0"), requests)
    }

    @Test
    fun answerArrivingAfterClear_isNotKept() = runTest {
        val supplements = createSupplements()
        val waiting = async { supplements.find(book("데미안")) }
        runCurrent()

        supplements.clear()

        assertEquals(found, waiting.await())
        supplements.find(book("데미안"))
        assertEquals(2, requests.size)
    }
    @Test
    fun requestStillWaiting_isNotSentAfterClear() = runTest {
        val supplements = createSupplements()
        val waiting = List(4) { index -> async { supplements.find(book("책 $index")) } }
        runCurrent()

        supplements.clear()

        assertNull(waiting.awaitAll().last())
        assertEquals(3, requests.size)
    }

    @Test
    fun savingBook_doesNotWaitBehindTheList() = runTest {
        val supplements = createSupplements()
        val listed = List(6) { index -> async { supplements.find(book("책 $index")) } }
        runCurrent()

        // 다섯 번째는 앞의 세 건 뒤에서 기다리는 중이다.
        val saving = async { supplements.find(book("책 4"), isUrgent = true) }
        runCurrent()

        assertEquals("책 4", requests.last())
        assertEquals(4, requests.size)
        assertEquals(found, saving.await())
        listed.awaitAll()
        assertEquals(6, requests.size)
    }

    @Test
    fun savingBook_joinsTheRequestAlreadySent() = runTest {
        val supplements = createSupplements()
        val listed = async { supplements.find(book("데미안")) }
        runCurrent()

        assertEquals(found, supplements.find(book("데미안"), isUrgent = true))
        listed.await()

        assertEquals(1, requests.size)
    }
}
