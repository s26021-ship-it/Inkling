package com.project.inkling.data.repository

import com.project.inkling.domain.DailyQuoteState
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveDailyQuoteTest {
    @Test
    fun noQuotes_isNoneUntilAQuoteIsAdded() = runTest {
        val fixture = createFixture()

        assertEquals(DailyQuoteState.None, fixture.dailyState())
        fixture.addQuote("1")
        assertEquals("1", fixture.dailyQuoteId())
    }

    @Test
    fun pick_staysTheSameWithinADay() = runTest {
        val fixture = createFixture("2")
        assertEquals("2", fixture.dailyQuoteId())

        // 새로 고르면 id가 앞선 이 문장이 뽑힌다.
        fixture.addQuote("1")

        assertEquals("2", fixture.dailyQuoteId())
    }

    @Test
    fun simultaneousSubscribers_seeOneQuoteWhileEarlierQuotesAreAdded() = runTest {
        repeat(200) {
            val fixture = createFixture("100")

            val shownIds = withContext(Dispatchers.Default) {
                // 시각이 같으면 id가 작은 문장이 앞서므로, 추가할 때마다 고를 문장이 바뀐다.
                val additions = launch {
                    for (number in 99 downTo 50) fixture.addQuote("$number".padStart(3, '0'))
                }
                val subscribers = List(16) { async { fixture.dailyQuoteId() } }
                additions.join()
                subscribers.awaitAll()
            }

            assertEquals(1, shownIds.toSet().size)
        }
    }

    @Test
    fun deletedPick_showsTheNextQuoteUntilRestored() = runTest {
        val fixture = createFixture("1", "2")
        val states = mutableListOf<DailyQuoteState>()
        backgroundScope.launch { fixture.quotes.observeDailyQuote().toList(states) }
        runCurrent()

        fixture.quotes.deleteQuote("1", undoWindow = Duration.INFINITE)
        runCurrent()
        fixture.quotes.restoreQuote("1")
        runCurrent()

        assertEquals(listOf("1", "2", "1"), states.shownIds())
        assertEquals(states[0], states[2])
    }

    @Test
    fun nextQuoteShownWhilePending_staysTheSameAfterThePurge() = runTest {
        val fixture = createFixture("1", "2", "3")
        // 네 번째 날의 문장 "1"은 첫날에도 보여 줘 지난 기록이 함께 지워진다.
        repeat(3) {
            fixture.dailyState()
            fixture.time.advanceBy(1.days)
        }
        val states = mutableListOf<DailyQuoteState>()
        backgroundScope.launch { fixture.quotes.observeDailyQuote().toList(states) }
        runCurrent()

        val deletionId = fixture.deleteAndGetId("1")
        runCurrent()
        assertEquals(listOf("1", "2"), states.shownIds())
        fixture.quotes.confirmDelete("1", deletionId)
        runCurrent()

        assertEquals(listOf("1", "2"), states.shownIds())
        assertEquals("2", fixture.dailyQuoteId())
    }

    @Test
    fun quoteSavedWhilePending_doesNotReplaceTheOneShown() = runTest {
        val fixture = createFixture("1", "3")
        fixture.time.advanceBy(1.days)
        assertEquals("1", fixture.dailyQuoteId())
        val deletionId = fixture.deleteAndGetId("1")
        assertEquals("3", fixture.dailyQuoteId())

        fixture.addQuote("2")

        assertEquals("3", fixture.dailyQuoteId())
        fixture.quotes.confirmDelete("1", deletionId)
        assertEquals("3", fixture.dailyQuoteId())
    }

    @Test
    fun quoteDeletedBeforeAnyoneLooked_isStillTodaysQuoteWhenRestored() = runTest {
        val fixture = createFixture("1", "2")

        fixture.deleteAndGetId("1")
        assertEquals("2", fixture.dailyQuoteId())
        fixture.quotes.restoreQuote("1")

        assertEquals("1", fixture.dailyQuoteId())
    }

    @Test
    fun deletingAMissingQuote_doesNotPickTodaysQuote() = runTest {
        val fixture = createFixture("2")

        assertEquals(DeleteQuoteResult.NotFound, fixture.quotes.deleteQuote("missing"))
        // 위에서 "2"를 골라 뒀다면 id가 앞선 이 문장이 뽑히지 않는다.
        fixture.addQuote("1")

        assertEquals("1", fixture.dailyQuoteId())
    }

    @Test
    fun lastQuote_isNoneWhilePendingAndComesBackWhenRestored() = runTest {
        val fixture = createFixture("1")
        val dailyState = fixture.dailyState()

        fixture.deleteAndGetId("1")
        assertEquals(DailyQuoteState.None, fixture.dailyState())
        fixture.quotes.restoreQuote("1")

        assertEquals(dailyState, fixture.dailyState())
    }

    @Test
    fun pendingOverMidnight_doesNotChangeTheNewDaysQuote() = runTest {
        for (isRestored in listOf(true, false)) {
            val fixture = createFixture("1", "2", "3")
            assertEquals("1", fixture.dailyQuoteId())
            val deletionId = fixture.deleteAndGetId("1")
            fixture.time.advanceBy(1.days)
            assertEquals("2", fixture.dailyQuoteId())

            if (isRestored) {
                fixture.quotes.restoreQuote("1")
            } else {
                fixture.quotes.confirmDelete("1", deletionId)
            }

            assertEquals("2", fixture.dailyQuoteId())
        }
    }

    @Test
    fun purgedPick_isReplacedAndNoneAfterTheLastOne() = runTest {
        val fixture = createFixture("1", "2")
        assertEquals("1", fixture.dailyQuoteId())

        fixture.deleteCompletely("1")
        assertEquals("2", fixture.dailyQuoteId())

        val deletionId = fixture.deleteAndGetId("2")
        assertEquals(DailyQuoteState.None, fixture.dailyState())
        fixture.quotes.confirmDelete("2", deletionId)
        assertEquals(DailyQuoteState.None, fixture.dailyState())
    }

    @Test
    fun deletedBook_isReplacedByAnotherBooksQuote() = runTest {
        val fixture = createFixture("1")
        fixture.books.addBook(sampleNewBook("other"))
        fixture.quotes.addQuotes("other", listOf(sampleNewQuote("9")))
        assertEquals("1", fixture.dailyQuoteId())

        fixture.books.deleteBook("book")

        assertEquals("9", fixture.dailyQuoteId())
    }

    @Test
    fun eachDay_showsAnotherQuoteAndThenTheOldestShown() = runTest {
        val fixture = createFixture("1", "2", "3")

        val quoteIds = List(5) {
            fixture.time.advanceBy(1.days)
            fixture.dailyQuoteId()
        }

        assertEquals(listOf("1", "2", "3", "1", "2"), quoteIds)
    }

    @Test
    fun date_followsTheZoneReadAtThatMoment() = runTest {
        val fixture = createFixture("1", "2")
        assertEquals(LocalDate.of(2026, 12, 23), fixture.shownState().date)

        fixture.time.currentZone = ZoneId.of("Pacific/Kiritimati")

        assertEquals(LocalDate.of(2026, 12, 23), fixture.shownState().date)
        fixture.time.instant = fixture.time.instant.plusSeconds(8 * 60 * 60)
        assertEquals(LocalDate.of(2026, 12, 24), fixture.shownState().date)
        assertEquals("2", fixture.dailyQuoteId())
    }

    @Test
    fun nextQuote_goesAroundWithoutChangingTheDailyPick() = runTest {
        val fixture = createFixture("1", "2", "3")
        val dailyState = fixture.dailyState()

        val shownIds = collectNextQuoteIds(fixture, startId = "1", count = 4)

        assertEquals(listOf("2", "3", "1", "2"), shownIds)
        assertEquals(dailyState, fixture.dailyState())
    }

    @Test
    fun nextQuote_handlesSingleAndDeletedQuotes() = runTest {
        val fixture = createFixture("1", "2", "3")

        val deletionId = fixture.deleteAndGetId("2")
        assertEquals("3", fixture.quotes.nextQuote("1")?.quote?.id)
        assertEquals("3", fixture.quotes.nextQuote("2")?.quote?.id)
        fixture.quotes.confirmDelete("2", deletionId)
        assertEquals("1", fixture.quotes.nextQuote("2")?.quote?.id)

        fixture.quotes.deleteQuote("3")
        assertNull(fixture.quotes.nextQuote("1"))
    }

    @Test
    fun nextQuote_movesFromPendingQuoteToTheOnlyOneLeft() = runTest {
        val fixture = createFixture("1", "2")

        fixture.deleteAndGetId("2")

        assertEquals("1", fixture.quotes.nextQuote("2")?.quote?.id)
    }

    private suspend fun TestScope.createFixture(vararg quoteIds: String): RecordTestFixture {
        return RecordTestFixture(applicationScope = backgroundScope).also { fixture ->
            fixture.books.addBook(sampleNewBook("book"))
            quoteIds.forEach { quoteId -> fixture.addQuote(quoteId) }
        }
    }

    private suspend fun RecordTestFixture.addQuote(quoteId: String) {
        quotes.addQuotes("book", listOf(sampleNewQuote(quoteId)))
    }

    private suspend fun RecordTestFixture.deleteAndGetId(quoteId: String): Long {
        val deleteResult = quotes.deleteQuote(quoteId, undoWindow = Duration.INFINITE)
        return (deleteResult as DeleteQuoteResult.Deleted).deletionId
    }

    private suspend fun RecordTestFixture.deleteCompletely(quoteId: String) {
        quotes.confirmDelete(quoteId, deleteAndGetId(quoteId))
    }

    private fun List<DailyQuoteState>.shownIds() =
        map { (it as? DailyQuoteState.Shown)?.quote?.quote?.id }

    private suspend fun RecordTestFixture.dailyState() = quotes.observeDailyQuote().first()

    private suspend fun RecordTestFixture.shownState() = dailyState() as DailyQuoteState.Shown

    private suspend fun RecordTestFixture.dailyQuoteId() = shownState().quote.quote.id

    private suspend fun collectNextQuoteIds(
        fixture: RecordTestFixture,
        startId: String,
        count: Int,
    ): List<String> {
        val shownIds = mutableListOf<String>()
        repeat(count) {
            val currentId = shownIds.lastOrNull() ?: startId
            shownIds += fixture.quotes.nextQuote(currentId)!!.quote.id
        }
        return shownIds
    }
}
