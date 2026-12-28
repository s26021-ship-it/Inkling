package com.project.inkling.data.backup

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.repository.CloseFixturesRule
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.createBookFixture
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DeviceBackupRepositoryTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    @get:Rule
    val folder = TemporaryFolder(targetContext.cacheDir)

    private val document by lazy { folder.newFile("backup.json") }
    private val provider by lazy { FakeDocumentProvider(document) }

    @Test
    fun create_overwritesALongerFileAndCanBeReadBack() = runBlocking<Unit> {
        val fixture = createBookFixture("1", "2")
        document.writeText("x".repeat(100_000))
        val repository = repository(fixture)

        assertEquals(BackupCreateResult.CREATED, repository.createBackup(URI))

        val readResult = repository.readBackup(URI) as BackupReadResult.Ready
        assertEquals(1, readResult.file.books.size)
        assertEquals(listOf("1", "2"), readResult.file.quotes.map(BackupQuote::id))
        assertFalse(provider.isDeleted)
    }

    @Test
    fun failureBeforeOpening_keepsAnEarlierBackupAndRemovesAnEmptyFile() = runBlocking<Unit> {
        val withoutRecords = repository(RecordTestFixture())
        document.writeText("이전 백업")
        assertEquals(BackupCreateResult.NO_RECORDS, withoutRecords.createBackup(URI))
        assertEquals("이전 백업", document.readText())
        assertFalse(provider.isDeleted)

        provider.writeFailure = SecurityException()
        val withRecords = repository(createBookFixture("1"))
        assertEquals(BackupCreateResult.FAILED, withRecords.createBackup(URI))
        assertEquals("이전 백업", document.readText())
        assertFalse(provider.isDeleted)

        document.writeText("")
        assertEquals(BackupCreateResult.FAILED, withRecords.createBackup(URI))
        assertTrue(provider.isDeleted)
    }

    @Test
    fun tooManyRecords_areNotWritten() = runBlocking<Unit> {
        val fixture = createBookFixture()
        val quotes = List(11) { index ->
            sampleQuote("$index", "book").copy(text = "a".repeat(2_000_000))
        }
        BackupRecords(fixture.database, fixture.quoteDeletions, fixture.time)
            .merge(backupOf(listOf(sampleBook("book")), quotes))
        document.writeText("이전 백업")

        assertEquals(BackupCreateResult.TOO_LARGE, repository(fixture).createBackup(URI))

        assertEquals("이전 백업", document.readText())
    }

    @Test
    fun recordsThatCannotBeImported_areTooLargeToBackUp() = runBlocking<Unit> {
        val fixture = createBookFixture()
        val longQuote = sampleQuote("1", "book").copy(text = "a".repeat(MAX_TEXT_LENGTH + 1))
        BackupRecords(fixture.database, fixture.quoteDeletions, fixture.time)
            .merge(backupOf(listOf(sampleBook("book")), listOf(longQuote)))
        document.writeText("이전 백업")

        assertEquals(BackupCreateResult.TOO_LARGE, repository(fixture).createBackup(URI))

        assertEquals("이전 백업", document.readText())
    }

    @Test
    fun cancelledCreate_stillWritesTheWholeFile() = runBlocking<Unit> {
        val canOpen = CountDownLatch(1)
        provider.canOpenForWriting = canOpen
        val fixture = createBookFixture("1")
        val repository = repository(fixture)
        val creation = launch(Dispatchers.Default) { repository.createBackup(URI) }
        assertTrue(provider.isOpeningForWriting.await(10, TimeUnit.SECONDS))

        creation.cancelAndJoin()
        assertEquals(0, document.length())
        canOpen.countDown()

        withTimeout(10.seconds) {
            fixture.applicationScope.coroutineContext.job.children.toList().joinAll()
        }
        val readResult = repository.readBackup(URI) as BackupReadResult.Ready
        assertEquals(listOf("1"), readResult.file.quotes.map(BackupQuote::id))
    }

    @Test
    fun ownProviderAndFileAddresses_areNeverTouched() = runBlocking<Unit> {
        val repository = repository(createBookFixture("1"))
        document.writeText("")

        listOf(
            "content://${targetContext.packageName}.sharecards/cards/a",
            "content://0@${targetContext.packageName}.sharecards/cards/a",
            "file://${document.path}",
        ).forEach { address ->
            assertEquals(BackupCreateResult.FAILED, repository.createBackup(address))
            assertEquals(BackupReadResult.Failed, repository.readBackup(address))
        }

        assertEquals(0, provider.openCount.get())
        assertEquals(0, document.length())
        assertFalse(provider.isDeleted)
    }

    @Test
    fun failureWhileWriting_triesToRemoveTheFile() = runBlocking<Unit> {
        provider.isBrokenWhileWriting = true
        val repository = repository(createBookFixture("1"))

        assertEquals(BackupCreateResult.FAILED, repository.createBackup(URI))
        assertTrue(provider.isDeleted)

        provider.deleteFailure = UnsupportedOperationException()
        assertEquals(BackupCreateResult.FAILED, repository.createBackup(URI))
    }

    @Test
    fun read_countsBytesInsteadOfTrustingTheProvider() = runBlocking<Unit> {
        val repository = repository(RecordTestFixture())

        document.writeBytes(ByteArray(MAX_BACKUP_BYTES) { ' '.code.toByte() })
        assertEquals(BackupReadResult.Invalid, repository.readBackup(URI))

        document.appendText(" ")
        assertEquals(BackupReadResult.TooLarge, repository.readBackup(URI))
    }

    @Test
    fun read_turnsProviderFailuresIntoAResult() = runBlocking<Unit> {
        val repository = repository(RecordTestFixture())

        listOf(FileNotFoundException(), SecurityException(), IllegalStateException())
            .forEach { failure ->
                provider.readFailure = failure
                assertEquals(BackupReadResult.Failed, repository.readBackup(URI))
            }
    }

    private fun repository(fixture: RecordTestFixture): BackupRepository {
        val resolver = ContentResolver.wrap(provider)
        val context = object : ContextWrapper(targetContext) {
            override fun getContentResolver(): ContentResolver = resolver
        }
        return DeviceBackupRepository(
            context,
            BackupRecords(fixture.database, fixture.quoteDeletions, fixture.time),
            fixture.applicationScope,
        )
    }

    /** 문서 하나를 가진 문서 제공자. 다른 앱의 제공자처럼 여러 방식으로 실패한다. */
    private class FakeDocumentProvider(private val document: File) : ContentProvider() {
        @Volatile var readFailure: Exception? = null

        @Volatile var writeFailure: Exception? = null

        @Volatile var deleteFailure: Exception? = null

        @Volatile var isBrokenWhileWriting = false

        @Volatile var isDeleted = false

        @Volatile var canOpenForWriting: CountDownLatch? = null

        val isOpeningForWriting = CountDownLatch(1)

        val openCount = AtomicInteger()

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            openCount.incrementAndGet()
            val isWriting = "w" in mode
            if (isWriting) {
                isOpeningForWriting.countDown()
                canOpenForWriting?.await()
            }
            (if (isWriting) writeFailure else readFailure)?.let { failure -> throw failure }
            // 읽기 전용으로 열어 주면 열기는 되고 쓸 때 실패한다.
            val openMode = if (isBrokenWhileWriting) "r" else mode
            return ParcelFileDescriptor.open(document, ParcelFileDescriptor.parseMode(openMode))
        }

        override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
            check(method == "android:deleteDocument")
            deleteFailure?.let { failure -> throw failure }
            isDeleted = true
            return Bundle()
        }

        override fun onCreate() = true

        override fun getType(uri: Uri) = "application/json"

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            selection: String?,
            selectionArgs: Array<String>?,
            sortOrder: String?,
        ): Cursor? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            args: Array<String>?,
        ) = 0
    }

    private companion object {
        const val URI = "content://documents/document/backup"
        val targetContext: Context
            get() = InstrumentationRegistry.getInstrumentation().targetContext
    }
}
