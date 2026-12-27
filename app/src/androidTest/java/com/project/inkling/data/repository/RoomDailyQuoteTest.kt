package com.project.inkling.data.repository

import com.project.inkling.domain.DailyQuoteState
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** ObserveDailyQuoteTest(JVM)와 같은 약속을 DB 저장소에서 확인한다. */
class RoomDailyQuoteTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    @Test
    fun noQuotes_isNoneUntilAQuoteIsAdded() = runBlocking<Unit> {
        val fixture = createFixture()

        assertEquals(DailyQuoteState.None, fixture.dailyState())
        fixture.addQuote("1")
        assertEquals("1", fixture.dailyQuoteId())
    }

    @Test
    fun pick_staysTheSameWithinADay() = runBlocking<Unit> {
        val fixture = createFixture("2")
        assertEquals("2", fixture.dailyQuoteId())

        // 새로 고르면 id가 앞선 이 문장이 뽑힌다.
        fixture.addQuote("1")

        assertEquals("2", fixture.dailyQuoteId())
    }

    @Test
    fun simultaneousSubscribers_seeOneQuoteWhileEarlierQuotesAreAdded() = runBlocking<Unit> {
        repeat(10) {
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
    fun deletedPick_showsTheNextQuoteUntilRestored() = runBlocking<Unit> {
        val fixture = createFixture("1", "2")
        val states = fixture.collectDailyStates()
        states.awaitShown("1")

        fixture.quotes.deleteQuote("1", undoWindow = Duration.INFINITE)
        states.awaitShown("1", "2")
        fixture.quotes.restoreQuote("1")

        states.awaitShown("1", "2", "1")
        assertEquals(states.value[0], states.value[2])
    }

    @Test
    fun nextQuoteShownWhilePending_staysTheSameAfterThePurge() = runBlocking<Unit> {
        val fixture = createFixture("1", "2", "3")
        // 네 번째 날의 문장 "1"은 첫날에도 보여 줘 지난 기록이 함께 지워진다.
        repeat(3) {
            fixture.dailyState()
            fixture.time.advanceBy(1.days)
        }
        val states = fixture.collectDailyStates()
        states.awaitShown("1")

        val deletionId = fixture.deleteAndGetId("1")
        states.awaitShown("1", "2")
        fixture.confirmAndWait("1", deletionId)
        // 지운 뒤의 알림이 늦게 와도 값이 같아 더 보내지 않는다.
        delay(500)

        states.awaitShown("1", "2")
        assertEquals("2", fixture.dailyQuoteId())
    }

    @Test
    fun quoteSavedWhilePending_doesNotReplaceTheOneShown() = runBlocking<Unit> {
        val fixture = createFixture("1", "3")
        fixture.time.advanceBy(1.days)
        assertEquals("1", fixture.dailyQuoteId())
        val deletionId = fixture.deleteAndGetId("1")
        assertEquals("3", fixture.dailyQuoteId())

        fixture.addQuote("2")

        assertEquals("3", fixture.dailyQuoteId())
        fixture.confirmAndWait("1", deletionId)
        assertEquals("3", fixture.dailyQuoteId())
    }

    @Test
    fun quoteDeletedBeforeAnyoneLooked_isStillTodaysQuoteWhenRestored() = runBlocking<Unit> {
        val fixture = createFixture("1", "2")

        fixture.deleteAndGetId("1")
        assertEquals("2", fixture.dailyQuoteId())
        fixture.quotes.restoreQuote("1")

        assertEquals("1", fixture.dailyQuoteId())
    }

    @Test
    fun deletingAMissingQuote_doesNotPickTodaysQuote() = runBlocking<Unit> {
        val fixture = createFixture("2")

        assertEquals(DeleteQuoteResult.NotFound, fixture.quotes.deleteQuote("missing"))
        // 위에서 "2"를 골라 뒀다면 id가 앞선 이 문장이 뽑히지 않는다.
        fixture.addQuote("1")

        assertEquals("1", fixture.dailyQuoteId())
    }

    @Test
    fun lastQuote_isNoneWhilePendingAndComesBackWhenRestored() = runBlocking<Unit> {
        val fixture = createFixture("1")
        val dailyState = fixture.dailyState()

        fixture.deleteAndGetId("1")
        assertEquals(DailyQuoteState.None, fixture.dailyState())
        fixture.quotes.restoreQuote("1")

        assertEquals(dailyState, fixture.dailyState())
    }

    @Test
    fun pendingOverMidnight_doesNotChangeTheNewDaysQuote() = runBlocking<Unit> {
        for (isRestored in listOf(true, false)) {
            val fixture = createFixture("1", "2", "3")
            assertEquals("1", fixture.dailyQuoteId())
            val deletionId = fixture.deleteAndGetId("1")
            fixture.time.advanceBy(1.days)
            assertEquals("2", fixture.dailyQuoteId())

            if (isRestored) {
                fixture.quotes.restoreQuote("1")
            } else {
                fixture.confirmAndWait("1", deletionId)
            }

            assertEquals("2", fixture.dailyQuoteId())
        }
    }

    @Test
    fun purgedPick_isReplacedAndNoneAfterTheLastOne() = runBlocking<Unit> {
        val fixture = createFixture("1", "2")
        assertEquals("1", fixture.dailyQuoteId())

        fixture.deleteCompletely("1")
        assertEquals("2", fixture.dailyQuoteId())

        val deletionId = fixture.deleteAndGetId("2")
        assertEquals(DailyQuoteState.None, fixture.dailyState())
        fixture.confirmAndWait("2", deletionId)
        assertEquals(DailyQuoteState.None, fixture.dailyState())
    }

    @Test
    fun deletedBook_isReplacedByAnotherBooksQuote() = runBlocking<Unit> {
        val fixture = createFixture("1")
        fixture.books.addBook(sampleNewBook("other"))
        fixture.quotes.addQuotes("other", listOf(sampleNewQuote("9")))
        assertEquals("1", fixture.dailyQuoteId())

        fixture.books.deleteBook("book")

        assertEquals("9", fixture.dailyQuoteId())
    }

    @Test
    fun eachDay_showsAnotherQuoteAndThenTheOldestShown() = runBlocking<Unit> {
        val fixture = createFixture("1", "2", "3")

        val quoteIds = List(5) {
            fixture.time.advanceBy(1.days)
            fixture.dailyQuoteId()
        }

        assertEquals(listOf("1", "2", "3", "1", "2"), quoteIds)
    }

    @Test
    fun date_followsTheZoneReadAtThatMoment() = runBlocking<Unit> {
        val fixture = createFixture("1", "2")
        assertEquals(LocalDate.of(2026, 12, 23), fixture.shownState().date)

        fixture.time.currentZone = ZoneId.of("Pacific/Kiritimati")

        assertEquals(LocalDate.of(2026, 12, 23), fixture.shownState().date)
        fixture.time.instant = fixture.time.instant.plusSeconds(8 * 60 * 60)
        assertEquals(LocalDate.of(2026, 12, 24), fixture.shownState().date)
        assertEquals("2", fixture.dailyQuoteId())
    }

    @Test
    fun nextQuote_goesAroundWithoutChangingTheDailyPick() = runBlocking<Unit> {
        val fixture = createFixture("1", "2", "3")
        val dailyState = fixture.dailyState()

        val shownIds = collectNextQuoteIds(fixture, startId = "1", count = 4)

        assertEquals(listOf("2", "3", "1", "2"), shownIds)
        assertEquals(dailyState, fixture.dailyState())
    }

    @Test
    fun nextQuote_handlesSingleAndDeletedQuotes() = runBlocking<Unit> {
        val fixture = createFixture("1", "2", "3")

        val deletionId = fixture.deleteAndGetId("2")
        assertEquals("3", fixture.quotes.nextQuote("1")?.quote?.id)
        assertEquals("3", fixture.quotes.nextQuote("2")?.quote?.id)
        fixture.confirmAndWait("2", deletionId)
        assertEquals("1", fixture.quotes.nextQuote("2")?.quote?.id)

        fixture.quotes.deleteQuote("3")
        assertNull(fixture.quotes.nextQuote("1"))
    }

    @Test
    fun nextQuote_movesFromPendingQuoteToTheOnlyOneLeft() = runBlocking<Unit> {
        val fixture = createFixture("1", "2")

        fixture.deleteAndGetId("2")

        assertEquals("1", fixture.quotes.nextQuote("2")?.quote?.id)
    }

    private suspend fun createFixture(vararg quoteIds: String) = createBookFixture(*quoteIds)

    private suspend fun RecordTestFixture.addQuote(quoteId: String) = addQuotes(quoteId)

    private suspend fun RecordTestFixture.deleteCompletely(quoteId: String) {
        confirmAndWait(quoteId, deleteAndGetId(quoteId))
    }

    private suspend fun RecordTestFixture.shownState() = dailyState() as DailyQuoteState.Shown

    private fun RecordTestFixture.collectDailyStates(): StateFlow<List<DailyQuoteState>> {
        val states = MutableStateFlow(emptyList<DailyQuoteState>())
        applicationScope.launch {
            quotes.observeDailyQuote().collect { state -> states.update { it + state } }
        }
        return states
    }

    private suspend fun StateFlow<List<DailyQuoteState>>.awaitShown(vararg quoteIds: String) {
        withTimeout(10_000) { first { it.size >= quoteIds.size } }
        assertEquals(quoteIds.toList(), value.map { it.quoteId })
    }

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
