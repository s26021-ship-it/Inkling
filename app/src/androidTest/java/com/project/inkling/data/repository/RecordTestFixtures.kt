package com.project.inkling.data.repository

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.db.InklingDatabase
import com.project.inkling.data.db.RecordsCallback
import com.project.inkling.data.draft.DraftDatabase
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.createInMemoryDraftDatabase
import com.project.inkling.data.draft.inMemoryDraftStore
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.DailyQuoteState
import com.project.inkling.domain.NewBook
import com.project.inkling.domain.NewQuote
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

class FakeCurrentTime(
    @Volatile var instant: Instant = Instant.parse("2026-12-23T03:00:00Z"),
    @Volatile var currentZone: ZoneId = ZoneId.of("Asia/Seoul"),
) : CurrentTime {
    override fun now(): Instant = instant

    override fun zone(): ZoneId = currentZone

    fun advanceBy(duration: Duration) {
        instant += duration.toJavaDuration()
    }
}

internal class FixedRecordsProvider(private val records: InitialRecords) : InitialRecordsProvider {
    @Volatile
    var createdCount = 0

    override fun createInitialRecords(): InitialRecords {
        createdCount += 1
        return records
    }
}

private val targetContext: Context
    get() = InstrumentationRegistry.getInstrumentation().targetContext

internal fun memoryDatabase(provider: InitialRecordsProvider): InklingDatabase {
    return Room.inMemoryDatabaseBuilder<InklingDatabase>(targetContext)
        .addCallback(RecordsCallback(provider))
        .build()
}

internal fun fileDatabase(name: String, provider: InitialRecordsProvider): InklingDatabase {
    return Room.databaseBuilder<InklingDatabase>(targetContext, name)
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .addCallback(RecordsCallback(provider))
        .build()
}

/** DB 파일과 WAL 파일에 [text]의 바이트가 있는지 본다. */
internal fun isTextInFiles(databaseName: String, text: String): Boolean {
    // 한 바이트를 한 글자로 바꿔 찾는다.
    val searchedBytes = text.toByteArray().toString(Charsets.ISO_8859_1)
    return databaseFiles(databaseName)
        .filter(File::exists)
        .any { file -> searchedBytes in file.readBytes().toString(Charsets.ISO_8859_1) }
}

// 앱이 갑자기 끝난 것처럼, 열려 있는 DB의 파일을 WAL까지 그대로 옮긴다.
internal fun copyDatabaseFiles(sourceName: String, copyName: String) {
    databaseFiles(sourceName).zip(databaseFiles(copyName)).forEach { (source, copy) ->
        source.copyTo(copy, overwrite = true)
    }
}

private fun databaseFiles(databaseName: String): List<File> {
    val databaseFile = targetContext.getDatabasePath(databaseName)
    return listOf(databaseFile, File("${databaseFile.path}-wal"))
}

internal fun deleteDatabaseFile(name: String) {
    targetContext.deleteDatabase(name)
}

/** JVM 테스트의 같은 이름과 쓰임이 같고 저장소만 Room이다. Room은 실제 스레드에서 돌아 시간도 실제로 흐른다. */
internal class RecordTestFixture(
    initialRecords: InitialRecords = InitialRecords(),
    val database: InklingDatabase = memoryDatabase(FixedRecordsProvider(initialRecords)),
    val time: FakeCurrentTime = FakeCurrentTime(),
    // 넘긴 DB는 부른 쪽이 닫는다.
    draftDatabase: DraftDatabase? = null,
    otherDrafts: DraftStore? = null,
) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val quoteDeletions = QuoteDeletions(database, applicationScope)
    private val roomBooks = RoomBookRepository(database, quoteDeletions, time)
    val books: BookRepository = roomBooks
    val quotes: QuoteRepository =
        RoomQuoteRepository(database, quoteDeletions, time, applicationScope)
    private val ownDraftDatabase = createInMemoryDraftDatabase()
    val drafts: DraftStore =
        otherDrafts ?: inMemoryDraftStore(draftDatabase ?: ownDraftDatabase, time)
    val records: RecordsRepository = RoomRecordsRepository(database, quoteDeletions, drafts)
    val settings: SettingsRepository = InMemorySettingsRepository(
        recordStore = InMemoryRecordStore(
            initialRecordsProvider = FixedRecordsProvider(InitialRecords()),
            applicationScope = applicationScope,
        ),
        bookPresence = roomBooks,
    )

    suspend fun addQuotes(vararg quoteIds: String) {
        quotes.addQuotes("book", quoteIds.map { quoteId -> sampleNewQuote(quoteId) })
    }

    suspend fun deleteAndGetId(quoteId: String, undoWindow: Duration = Duration.INFINITE): Long {
        return (quotes.deleteQuote(quoteId, undoWindow) as DeleteQuoteResult.Deleted).deletionId
    }

    // 확정은 차례만 잡고 돌아오므로, 같은 줄에 선 다른 일이 끝날 때까지 기다린다.
    suspend fun confirmAndWait(quoteId: String, deletionId: Long) {
        quotes.confirmDelete(quoteId, deletionId)
        quotes.restoreQuote("no-such-quote")
    }

    suspend fun dailyState(): DailyQuoteState = quotes.observeDailyQuote().first()

    suspend fun dailyQuoteId(): String? = dailyState().quoteId

    fun numbers(sql: String): List<Long?> {
        return database.query(sql, null).use { cursor ->
            List(cursor.count) { row ->
                cursor.moveToPosition(row)
                if (cursor.isNull(0)) null else cursor.getLong(0)
            }
        }
    }

    fun texts(sql: String): List<String> {
        return database.query(sql, null).use { cursor ->
            List(cursor.count) { row ->
                cursor.moveToPosition(row)
                cursor.getString(0)
            }
        }
    }

    init {
        openFixtures += this
    }

    // 닫힌 DB를 쓰는 일이 남지 않게 진행 중인 일을 먼저 끝낸다. 두 번 불러도 된다.
    fun close() {
        if (!openFixtures.remove(this)) return
        runBlocking { applicationScope.coroutineContext.job.cancelAndJoin() }
        database.close()
        ownDraftDatabase.close()
    }

    companion object {
        private val openFixtures = CopyOnWriteArraySet<RecordTestFixture>()

        fun closeAll() = openFixtures.forEach(RecordTestFixture::close)
    }
}

/** 테스트가 만든 [RecordTestFixture]를 성공하든 실패하든 끝에서 모두 닫는다. */
class CloseFixturesRule : ExternalResource() {
    override fun after() = RecordTestFixture.closeAll()
}

internal val DailyQuoteState.quoteId: String?
    get() = (this as? DailyQuoteState.Shown)?.quote?.quote?.id

internal suspend fun createBookFixture(vararg quoteIds: String): RecordTestFixture {
    return RecordTestFixture().also { fixture ->
        fixture.books.addBook(sampleNewBook("book"))
        quoteIds.forEach { quoteId -> fixture.addQuotes(quoteId) }
    }
}

fun sampleNewBook(
    id: String,
    title: String = id,
    author: String = "저자",
) = NewBook(
    id = id,
    title = title,
    author = author,
    source = BookSource.LIBRARY,
)

fun sampleNewQuote(
    id: String,
    page: Int? = null,
    thought: String? = null,
) = NewQuote(
    id = id,
    text = "문장 $id",
    page = page,
    thought = thought,
)
