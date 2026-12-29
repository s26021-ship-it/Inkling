package com.project.inkling.ui.settings

import com.project.inkling.R
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.RecordsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.QuoteFont
import com.project.inkling.domain.ReadingStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun uiState_startsLoading() = runTest {
        val fixture = RecordTestFixture(backgroundScope)

        assertEquals(SettingsUiState.Loading, viewModel(fixture).uiState.value)
    }

    @Test
    fun finishedCount_countsOnlyThisYear() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.finishBook("lastDay", LocalDate.of(2025, 12, 31))
        fixture.finishBook("firstDay", LocalDate.of(2026, 1, 1))
        val viewModel = viewModel(fixture)

        collect(viewModel)

        assertEquals(1, viewModel.content().finishedBookCount)
    }

    @Test
    fun quoteCounts_splitAtMonthBoundaryInDeviceZone() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("book"))
        // 서울은 12월 1일 0시 30분, UTC는 아직 11월이다.
        fixture.time.instant = Instant.parse("2026-11-30T14:59:00Z")
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("november")))
        fixture.time.instant = Instant.parse("2026-11-30T15:30:00Z")
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("december")))
        val viewModel = viewModel(fixture)

        collect(viewModel)

        assertEquals(2, viewModel.content().quoteCount)
        assertEquals(1, viewModel.content().monthlyQuoteCount)
    }

    @Test
    fun statistics_readTodayAgainAfterResubscribe() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.finishBook("book", LocalDate.of(2026, 12, 1))
        val viewModel = viewModel(fixture)
        val firstCollection = collect(viewModel)
        assertEquals(1, viewModel.content().finishedBookCount)

        firstCollection.cancel()
        testScheduler.advanceTimeBy(6_000)
        testScheduler.runCurrent()
        fixture.time.instant = Instant.parse("2027-01-02T03:00:00Z")
        fixture.time.currentZone = ZoneId.of("Asia/Seoul")
        collect(viewModel)

        assertEquals(0, viewModel.content().finishedBookCount)
    }

    @Test
    fun notificationToggle_savesSetting() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = viewModel(fixture)
        collect(viewModel)

        viewModel.setNotificationEnabled(true)

        assertTrue(viewModel.content().isNotificationEnabled)
        assertTrue(fixture.settings.observeSettings().first().isNotificationEnabled)
    }

    @Test
    fun deviceValues_withoutPermissionCloseTimePicker() {
        val content = SettingsUiState.Content(
            isNotificationEnabled = true,
            timePickerTime = LocalTime.of(8, 0),
        )

        val denied = content.withDeviceValues(isNotificationPermitted = false, appVersion = "1.0")

        assertNull(denied.timePickerTime)
        assertFalse(denied.isNotificationOn)
        assertEquals("1.0", denied.appVersion)
        assertTrue(denied.isNotificationEnabled)
    }

    @Test
    fun backupDialog_waitsForOtherWindowsToClose() {
        val content = SettingsUiState.Content()
        val timePicker = content.copy(timePickerTime = LocalTime.of(8, 0))
        val deleteDialog = content.copy(deleteDialog = DeleteRecordsDialog(quoteCount = 1))
        val quoteFontSheet = content.copy(isQuoteFontSheetOpen = true)

        val shown = content.withBackupDialog(BackupDialog.Create)

        assertEquals(content.copy(backupDialog = BackupDialog.Create), shown)
        assertEquals(timePicker, timePicker.withBackupDialog(BackupDialog.Create))
        assertEquals(deleteDialog, deleteDialog.withBackupDialog(BackupDialog.Create))
        assertEquals(quoteFontSheet, quoteFontSheet.withBackupDialog(BackupDialog.Create))
    }

    @Test
    fun timePicker_opensWithSavedTimeAndSavesOnlyOnConfirm() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.settings.setNotificationTime(LocalTime.of(21, 7))
        val viewModel = viewModel(fixture)
        collect(viewModel)

        viewModel.openTimePicker()
        assertEquals(LocalTime.of(21, 7), viewModel.content().timePickerTime)

        viewModel.selectPickerTime(LocalTime.of(22, 10))
        assertEquals(LocalTime.of(21, 7), viewModel.content().notificationTime)

        viewModel.confirmPickerTime()
        assertEquals(LocalTime.of(22, 10), viewModel.content().notificationTime)

        viewModel.dismissTimePicker()
        assertNull(viewModel.content().timePickerTime)
    }

    @Test
    fun timePicker_dismissDiscardsSelection() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = viewModel(fixture)
        collect(viewModel)

        viewModel.openTimePicker()
        viewModel.selectPickerTime(LocalTime.of(10, 0))
        viewModel.dismissTimePicker()

        assertEquals(LocalTime.of(8, 0), viewModel.content().notificationTime)
    }

    @Test
    fun timePicker_repeatedConfirmSavesOnce() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        val settings = CountingSettingsRepository(fixture.settings)
        val viewModel = SettingsViewModel(
            fixture.books, fixture.quotes, settings, fixture.records, fixture.time,
        )
        collect(viewModel)
        viewModel.openTimePicker()
        viewModel.selectPickerTime(LocalTime.of(9, 0))

        viewModel.confirmPickerTime()
        viewModel.confirmPickerTime()

        assertEquals(1, settings.savedTimeCount)
    }

    @Test
    fun quoteFontSheet_savesChoiceRightAwayAndClosesOnDismiss() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = viewModel(fixture)
        collect(viewModel)
        assertEquals(QuoteFont.DEFAULT, viewModel.content().quoteFont)

        viewModel.openQuoteFontSheet()
        viewModel.selectQuoteFont(QuoteFont.GOWUN_BATANG)

        assertTrue(viewModel.content().isQuoteFontSheetOpen)
        assertEquals(QuoteFont.GOWUN_BATANG, viewModel.content().quoteFont)
        assertEquals(QuoteFont.GOWUN_BATANG, fixture.settings.observeSettings().first().quoteFont)

        viewModel.dismissQuoteFontSheet()
        assertFalse(viewModel.content().isQuoteFontSheetOpen)
    }

    @Test
    fun quoteFontSheet_neverOpensOverAnotherWindow() = runTest {
        val viewModel = viewModel(RecordTestFixture(backgroundScope))
        collect(viewModel)

        viewModel.openDeleteDialog(1)
        viewModel.openQuoteFontSheet()
        assertFalse(viewModel.content().isQuoteFontSheetOpen)

        viewModel.dismissDeleteDialog()
        viewModel.openTimePicker()
        viewModel.openQuoteFontSheet()
        assertFalse(viewModel.content().isQuoteFontSheetOpen)

        viewModel.dismissTimePicker()
        viewModel.openQuoteFontSheet()
        assertTrue(viewModel.content().isQuoteFontSheetOpen)

        viewModel.openTimePicker()
        viewModel.openDeleteDialog(1)
        assertNull(viewModel.content().timePickerTime)
        assertNull(viewModel.content().deleteDialog)
    }

    @Test
    fun timePicker_staysClosedIfQuoteFontSheetOpensWhileReadingTime() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        val settings = SlowSettingsRepository(fixture.settings)
        val viewModel = SettingsViewModel(
            fixture.books, fixture.quotes, settings, fixture.records, fixture.time,
        )
        collect(viewModel)

        settings.canRead = CompletableDeferred()
        viewModel.openTimePicker()
        viewModel.openQuoteFontSheet()
        settings.canRead.complete(Unit)

        assertTrue(viewModel.content().isQuoteFontSheetOpen)
        assertNull(viewModel.content().timePickerTime)
    }

    @Test
    fun deleteDialog_keepsQuoteCountFromOpenTime() = runTest {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.books.addBook(sampleNewBook("book"))
        val viewModel = viewModel(fixture)
        collect(viewModel)

        viewModel.openDeleteDialog(48)
        fixture.quotes.addQuotes("book", listOf(sampleNewQuote("later")))

        assertEquals(DeleteRecordsDialog(quoteCount = 48), viewModel.content().deleteDialog)
    }

    @Test
    fun cancelDelete_neverClears() = runTest {
        val records = SlowRecordsRepository()
        val viewModel = viewModel(RecordTestFixture(backgroundScope), records)
        collect(viewModel)

        viewModel.openDeleteDialog(1)
        viewModel.dismissDeleteDialog()

        assertNull(viewModel.content().deleteDialog)
        assertEquals(0, records.callCount)
    }

    @Test
    fun confirmDelete_clearsOnceAndReportsAfterFinish() = runTest {
        val records = SlowRecordsRepository()
        val viewModel = viewModel(RecordTestFixture(backgroundScope), records)
        collect(viewModel)
        viewModel.openDeleteDialog(1)

        viewModel.confirmDelete()
        viewModel.confirmDelete()
        viewModel.dismissDeleteDialog()

        assertEquals(1, records.callCount)
        assertTrue(viewModel.content().deleteDialog!!.isClearing)
        assertFalse(viewModel.isRecordsCleared.value)

        records.finish.complete(Unit)

        assertNull(viewModel.content().deleteDialog)
        assertTrue(viewModel.isRecordsCleared.value)
        assertTrue(viewModel.consumeRecordsCleared())
        assertFalse(viewModel.consumeRecordsCleared())
    }

    @Test
    fun confirmDelete_afterImmediateFinishIgnoresSecondTap() = runTest {
        val records = SlowRecordsRepository().apply { finish.complete(Unit) }
        val viewModel = viewModel(RecordTestFixture(backgroundScope), records)
        collect(viewModel)
        viewModel.openDeleteDialog(1)

        viewModel.confirmDelete()
        viewModel.confirmDelete()

        assertEquals(1, records.callCount)
    }

    @Test
    fun confirmDelete_failureClosesDialogWithToastAndCanBeRetried() = runTest {
        val records = SlowRecordsRepository()
        val viewModel = viewModel(RecordTestFixture(backgroundScope), records)
        collect(viewModel)
        viewModel.openDeleteDialog(1)

        viewModel.confirmDelete()
        records.finish.completeExceptionally(IllegalStateException())

        assertNull(viewModel.content().deleteDialog)
        assertEquals(R.string.settings_delete_failed, viewModel.content().toast?.message?.textId)
        assertFalse(viewModel.isRecordsCleared.value)

        records.finish = CompletableDeferred(Unit)
        viewModel.openDeleteDialog(1)
        viewModel.confirmDelete()
        assertTrue(viewModel.isRecordsCleared.value)
    }

    @Test
    fun toast_getsNewIdEachTimeAndDismissesOnlyThatId() = runTest {
        val viewModel = viewModel(RecordTestFixture(backgroundScope))
        collect(viewModel)

        viewModel.showPreparingToast()
        val firstId = viewModel.content().toast!!.id
        viewModel.showPreparingToast()
        val secondId = viewModel.content().toast!!.id
        viewModel.dismissToast(firstId)

        assertNotEquals(firstId, secondId)
        assertEquals(secondId, viewModel.content().toast?.id)

        viewModel.dismissToast(secondId)
        assertNull(viewModel.content().toast)
    }

    private fun viewModel(
        fixture: RecordTestFixture,
        records: RecordsRepository = fixture.records,
    ) = SettingsViewModel(fixture.books, fixture.quotes, fixture.settings, records, fixture.time)

    private fun TestScope.collect(viewModel: SettingsViewModel): Job =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

    private fun SettingsViewModel.content() = uiState.value as SettingsUiState.Content

    private suspend fun RecordTestFixture.finishBook(id: String, endDate: LocalDate) {
        books.addBook(sampleNewBook(id))
        books.saveReview(id, ReadingStatus.FINISHED, null, null, endDate, null)
    }

    private class SlowRecordsRepository : RecordsRepository {
        var finish = CompletableDeferred<Unit>()
        var callCount = 0

        override suspend fun clearAllRecords() {
            callCount++
            finish.await()
        }
    }

    private class SlowSettingsRepository(
        private val delegate: SettingsRepository,
    ) : SettingsRepository by delegate {
        var canRead = CompletableDeferred(Unit)

        override fun observeSettings(): Flow<AppSettings> = flow {
            canRead.await()
            emitAll(delegate.observeSettings())
        }
    }

    private class CountingSettingsRepository(
        private val delegate: SettingsRepository,
    ) : SettingsRepository by delegate {
        var savedTimeCount = 0

        override suspend fun setNotificationTime(time: LocalTime) {
            savedTimeCount++
            delegate.setNotificationTime(time)
        }
    }
}
