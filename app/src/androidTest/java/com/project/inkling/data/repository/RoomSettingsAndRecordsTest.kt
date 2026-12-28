package com.project.inkling.data.repository

import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.QuoteFont
import java.time.LocalTime
import kotlin.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

/** InMemorySettingsAndRecordsTest(JVM)와 같은 약속을 DB 저장소에서 확인한다. */
class RoomSettingsAndRecordsTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    @Test
    fun settings_startWithNotificationOffAtEight() = runBlocking<Unit> {
        val fixture = RecordTestFixture()

        assertEquals(
            AppSettings(
                isStartScreenSeen = false,
                isNotificationEnabled = false,
                notificationTime = LocalTime.of(8, 0),
                isNotificationGuideSeen = false,
                lastSelectedBookId = null,
                quoteFont = QuoteFont.NOTO_SERIF,
            ),
            fixture.settings.observeSettings().first(),
        )
    }

    @Test
    fun setLastSelectedBook_ignoresMissingBook() = runBlocking<Unit> {
        val fixture = RecordTestFixture()
        fixture.books.addBook(sampleNewBook("a"))

        assertEquals(UpdateResult.Updated, fixture.settings.setLastSelectedBook("a"))
        assertEquals(UpdateResult.NotFound, fixture.settings.setLastSelectedBook("missing"))
        assertEquals("a", fixture.settings.observeSettings().first().lastSelectedBookId)
    }

    @Test
    fun clearAllRecords_removesRecordsAndKeepsOtherSettings() = runBlocking<Unit> {
        val fixture = RecordTestFixture()
        fixture.books.addBook(sampleNewBook("a"))
        fixture.quotes.addQuotes("a", listOf(sampleNewQuote("1"), sampleNewQuote("2")))
        fixture.quotes.observeDailyQuote().first()
        fixture.quotes.deleteQuote("2", undoWindow = Duration.INFINITE)
        fixture.settings.markStartScreenSeen()
        fixture.settings.markNotificationGuideSeen()
        fixture.settings.setNotificationEnabled(true)
        fixture.settings.setNotificationTime(LocalTime.of(21, 30))
        fixture.settings.setLastSelectedBook("a")
        fixture.settings.setQuoteFont(QuoteFont.GOWUN_DODUM)

        fixture.records.clearAllRecords()

        assertEquals(0, fixture.books.observeBookCount().first())
        assertEquals(0, fixture.quotes.observeQuoteCount().first())
        assertFalse(fixture.quotes.restoreQuote("2"))
        assertEquals(DailyQuoteState.None, fixture.quotes.observeDailyQuote().first())
        assertEquals(
            AppSettings(
                isStartScreenSeen = true,
                isNotificationEnabled = true,
                notificationTime = LocalTime.of(21, 30),
                isNotificationGuideSeen = true,
                lastSelectedBookId = null,
                quoteFont = QuoteFont.GOWUN_DODUM,
            ),
            fixture.settings.observeSettings().first(),
        )
    }
}
