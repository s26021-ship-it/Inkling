package com.project.inkling.ui.settings

import com.project.inkling.R
import com.project.inkling.data.backup.BackupCreateResult
import com.project.inkling.data.backup.BackupFile
import com.project.inkling.data.backup.BackupReadResult
import com.project.inkling.data.backup.BackupRepository
import com.project.inkling.data.backup.ImportedCounts
import com.project.inkling.data.backup.backupOf
import com.project.inkling.data.backup.sampleBook
import com.project.inkling.data.backup.sampleQuote
import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.ui.capture.MainDispatcherRule
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BackupViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val file = backupOf(listOf(sampleBook("b")), listOf(sampleQuote("q", "b")))
    private val repository = FakeBackupRepository()

    // 서울은 12월 24일, UTC는 아직 23일이다.
    private val time = FakeCurrentTime(instant = Instant.parse("2026-12-23T15:00:00Z"))
    private val viewModel = BackupViewModel(repository, time)

    @Test
    fun create_asksFirstAndNamesTheFileWithDeviceDate() {
        viewModel.requestCreate()
        assertEquals(BackupDialog.Create, viewModel.dialog.value)

        assertEquals("inkling-backup-2026-12-24.json", viewModel.confirmCreate())
        assertNull(viewModel.dialog.value)
        viewModel.saveTo("content://a")

        assertEquals(listOf("content://a"), repository.createdUris)
        assertOutcome(R.string.backup_created)
    }

    @Test
    fun create_withoutBooksOrWhenCountingFails_showsNoDialog() {
        repository.bookCount = 0
        viewModel.requestCreate()
        assertNull(viewModel.dialog.value)
        assertOutcome(R.string.backup_no_records)

        repository.bookCount = null
        viewModel.requestCreate()
        assertNull(viewModel.dialog.value)
        assertOutcome(R.string.backup_create_failed)
    }

    @Test
    fun createResults_haveTheirOwnMessages() {
        mapOf(
            BackupCreateResult.NO_RECORDS to R.string.backup_no_records,
            BackupCreateResult.TOO_LARGE to R.string.backup_records_too_large,
            BackupCreateResult.FAILED to R.string.backup_create_failed,
        ).forEach { (createResult, textId) ->
            repository.createResult = CompletableDeferred(createResult)
            viewModel.saveTo("content://a")
            assertOutcome(textId)
        }
    }

    @Test
    fun repeatedTaps_startOnlyOnce() {
        viewModel.requestCreate()
        viewModel.requestCreate()
        assertEquals(1, repository.countCalls)
        assertFalse(viewModel.requestImport())
        assertNotNull(viewModel.confirmCreate())
        assertNull(viewModel.confirmCreate())

        repository.createResult = CompletableDeferred()
        viewModel.saveTo("content://a")
        viewModel.requestCreate()
        assertFalse(viewModel.requestImport())
        assertEquals(1, repository.countCalls)

        repository.createResult.complete(BackupCreateResult.CREATED)
        assertTrue(viewModel.requestImport())
    }

    @Test
    fun cancelledPickers_returnQuietlyToTheStart() {
        viewModel.requestCreate()
        viewModel.confirmCreate()
        viewModel.saveTo(null)
        assertNull(viewModel.outcome.value)

        assertTrue(viewModel.requestImport())
        viewModel.readFrom(null)
        assertNull(viewModel.outcome.value)

        viewModel.requestCreate()
        assertEquals(BackupDialog.Create, viewModel.dialog.value)
        viewModel.dismissDialog()
        assertNull(viewModel.dialog.value)
        assertTrue(viewModel.requestImport())
    }

    @Test
    fun missingPickerApp_isAFailureOfThatAction() {
        viewModel.requestCreate()
        viewModel.confirmCreate()
        viewModel.onCreateLaunchFailed()
        assertOutcome(R.string.backup_create_failed)

        assertTrue(viewModel.requestImport())
        viewModel.onImportLaunchFailed()
        assertOutcome(R.string.backup_read_failed)
        assertTrue(viewModel.requestImport())
    }

    @Test
    fun unreadableFiles_haveTheirOwnMessagesAndNoDialog() {
        mapOf(
            BackupReadResult.Invalid to R.string.backup_invalid_file,
            BackupReadResult.NewerVersion to R.string.backup_newer_version,
            BackupReadResult.TooLarge to R.string.backup_file_too_large,
            BackupReadResult.Failed to R.string.backup_read_failed,
        ).forEach { (readResult, textId) ->
            repository.readResult = readResult
            assertTrue(viewModel.requestImport())
            viewModel.readFrom("content://a")
            assertNull(viewModel.dialog.value)
            assertOutcome(textId)
        }
    }

    @Test
    fun import_showsCountsAndStaysOpenUntilItEnds() {
        repository.readResult = BackupReadResult.Ready(file)
        viewModel.readFrom("content://a")
        assertEquals(BackupDialog.Import(1, 1), viewModel.dialog.value)

        viewModel.confirmImport()
        viewModel.confirmImport()
        viewModel.dismissDialog()
        assertEquals(BackupDialog.Import(1, 1, isImporting = true), viewModel.dialog.value)
        assertEquals(listOf(file), repository.importedFiles)

        repository.importResult.complete(ImportedCounts(books = 0, quotes = 1))
        assertNull(viewModel.dialog.value)
        val outcome = viewModel.consumeOutcome()!!
        assertEquals(SettingsMessage(R.string.backup_imported, listOf("0", "1")), outcome.message)
        assertTrue(outcome.hasNewRecords)
        assertNull(viewModel.consumeOutcome())
    }

    @Test
    fun import_dismissedDialogForgetsTheFile() {
        repository.readResult = BackupReadResult.Ready(file)
        viewModel.readFrom("content://a")

        viewModel.dismissDialog()
        viewModel.confirmImport()

        assertTrue(repository.importedFiles.isEmpty())
        assertNull(viewModel.outcome.value)
        assertTrue(viewModel.requestImport())
    }

    @Test
    fun import_failureAndNothingNew_doNotReportNewRecords() {
        mapOf(
            null to R.string.backup_import_failed,
            ImportedCounts(0, 0) to R.string.backup_nothing_to_import,
        ).forEach { (importedCounts, textId) ->
            repository.readResult = BackupReadResult.Ready(file)
            repository.importResult = CompletableDeferred(importedCounts)
            viewModel.readFrom("content://a")
            viewModel.confirmImport()
            assertNull(viewModel.dialog.value)
            assertOutcome(textId)
        }
    }

    // 결과를 넘기는 화면은 값이 달라져야 다시 움직인다.
    @Test
    fun sameOutcomeTwice_isANewOutcome() {
        repository.bookCount = 0
        viewModel.requestCreate()
        val firstOutcome = viewModel.consumeOutcome()
        viewModel.requestCreate()

        assertFalse(firstOutcome == viewModel.consumeOutcome())
    }

    private fun assertOutcome(textId: Int) {
        val outcome = viewModel.consumeOutcome()!!
        assertEquals(SettingsMessage(textId), outcome.message)
        assertFalse(outcome.hasNewRecords)
        assertNull(viewModel.consumeOutcome())
    }

    private class FakeBackupRepository : BackupRepository {
        var bookCount: Int? = 1
        var countCalls = 0
        var createResult = CompletableDeferred(BackupCreateResult.CREATED)
        val createdUris = mutableListOf<String>()
        var readResult: BackupReadResult = BackupReadResult.Failed
        var importResult = CompletableDeferred<ImportedCounts?>()
        val importedFiles = mutableListOf<BackupFile>()

        override suspend fun countBooks(): Int? {
            countCalls++
            return bookCount
        }

        override suspend fun createBackup(documentUri: String): BackupCreateResult {
            createdUris += documentUri
            return createResult.await()
        }

        override suspend fun readBackup(documentUri: String): BackupReadResult = readResult

        override suspend fun importBackup(file: BackupFile): ImportedCounts? {
            importedFiles += file
            return importResult.await()
        }
    }
}
