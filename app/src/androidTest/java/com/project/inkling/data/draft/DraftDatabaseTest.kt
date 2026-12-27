package com.project.inkling.data.draft

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.DeviceCurrentTime
import com.project.inkling.data.repository.copyDatabaseFiles
import com.project.inkling.data.repository.isTextInFiles
import com.project.inkling.domain.ReadingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 실제 Room 위에서 파일에 남는지와 정리 쿼리를 본다. 앱의 draft.db와 다른 파일을 쓴다. */
class DraftDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Before
    fun setUp() {
        deleteTestDatabases()
    }

    @After
    fun tearDown() {
        scope.cancel()
        deleteTestDatabases()
    }

    private fun deleteTestDatabases() {
        listOf(TEST_DATABASE, COPY_DATABASE).forEach(context::deleteDatabase)
    }

    private fun <T> withDatabase(
        fileName: String = TEST_DATABASE,
        block: suspend (DraftDatabase) -> T,
    ): T {
        val database = DraftDatabase.create(context, fileName)
        return try {
            runBlocking { block(database) }
        } finally {
            database.close()
        }
    }

    private fun store(database: DraftDatabase) =
        RoomDraftStore(database.draftDao(), DeviceCurrentTime(), scope)

    @Test
    fun draft_isReadAfterReopeningDatabase_andStaysDeletedAfterDiscard() {
        val draft = quoteDraft("쓰던 \"문장\"\n둘째 줄")
        withDatabase { database ->
            val store = store(database)
            store.open(DraftKey.QuoteSave).save(draft)
            // 앞에 넣은 쓰기가 끝날 때까지 기다린다.
            store.read(DraftKey.DirectInput)
        }

        withDatabase { database ->
            val store = store(database)
            val session = store.open(DraftKey.QuoteSave)
            assertEquals(draft, session.read())
            session.discard()
            store.read(DraftKey.DirectInput)
        }

        withDatabase { database -> assertNull(store(database).read(DraftKey.QuoteSave)) }
    }

    @Test
    fun cleanUpQueries_skipExcludedKeys() = withDatabase { database ->
        val dao = database.draftDao()
        fun entity(key: String, bookId: String?, updatedAt: Long) =
            DraftEntity(key, formatVersion = 1, content = "", bookId, updatedAt)
        dao.upsert(entity("old", "a", updatedAt = 1))
        dao.upsert(entity("edge", "a", updatedAt = 10))
        dao.upsert(entity("other", "b", updatedAt = 11))
        dao.upsert(entity("none", null, updatedAt = 12))
        assertEquals(setOf("a", "b"), dao.findBookIds().toSet())

        dao.deleteOlderThan(10, excludedKeys = listOf("old"))
        assertEquals("old", dao.find("old")?.key)
        dao.deleteOlderThan(10, excludedKeys = emptyList())
        assertNull(dao.find("old"))
        assertEquals("edge", dao.find("edge")?.key)

        dao.deleteByBook("a", excludedKeys = listOf("edge"))
        assertEquals("edge", dao.find("edge")?.key)
        dao.deleteByBook("a", excludedKeys = emptyList())
        assertNull(dao.find("edge"))
        assertEquals("other", dao.find("other")?.key)

        assertTrue(store(database).clearAll())
        assertNull(dao.find("none"))
    }

    @Test
    fun clearAll_leavesNoTextInTheFiles() = withDatabase { database ->
        val store = store(database)
        store.leaveMarkedDrafts()
        assertTrue(isTextInFiles(TEST_DATABASE, MARKER))

        assertTrue(store.clearAll())

        assertFalse(isTextInFiles(TEST_DATABASE, MARKER))
    }

    /** 닫으면 SQLite가 스스로 WAL을 비우므로, 열려 있는 파일을 옮겨 갑자기 끝난 앱을 흉내 낸다. */
    @Test
    fun reopeningAfterDiscard_leavesNoTextInTheFiles() {
        withDatabase { database ->
            val store = store(database)
            store.leaveMarkedDrafts()
            listOf(
                DraftKey.QuoteSave,
                DraftKey.DirectInput,
                DraftKey.BookRegister,
                DraftKey.review("a"),
            ).forEach { key -> store.delete(key) }
            copyDatabaseFiles(TEST_DATABASE, COPY_DATABASE)
        }
        assertTrue(isTextInFiles(COPY_DATABASE, MARKER))

        withDatabase(COPY_DATABASE) { database ->
            assertNull(store(database).read(DraftKey.QuoteSave))
            assertFalse(isTextInFiles(COPY_DATABASE, MARKER))
        }
    }

    /** 다른 연결이 옛 내용을 읽는 중이면 WAL을 다 비울 수 없다. 그래도 삭제는 성공한다. */
    @Test
    fun clearAll_succeeds_whenCheckpointIsBlockedByAReader() = withDatabase { database ->
        val store = store(database)
        store.leaveMarkedDrafts()
        val path = checkNotNull(database.openHelper.writableDatabase.path)
        SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY).use { reader ->
            // Android는 BEGIN을 쓰기 잠금으로 바꾼다. SAVEPOINT는 읽던 시점만 붙잡는다.
            reader.execSQL("SAVEPOINT reading")
            reader.rawQuery("SELECT COUNT(*) FROM draft", null).use { it.moveToFirst() }

            assertTrue(store.clearAll())

            assertTrue(isTextInFiles(TEST_DATABASE, MARKER))
            assertNull(store.read(DraftKey.QuoteSave))
        }
    }

    private suspend fun DraftStore.leaveMarkedDrafts() {
        val savedReview = ReviewValues(ReadingStatus.WANT, null, null, null, null)
        leave(DraftKey.QuoteSave) { text -> quoteDraft(text) }
        leave(DraftKey.DirectInput) { text -> quoteDraft(text) }
        leave(DraftKey.BookRegister) { text ->
            BookRegisterDraft("new", text, "저자", "", "", null, null)
        }
        leave(DraftKey.review("a")) { text ->
            ReviewDraft("a", savedReview, savedReview.copy(review = text), false)
        }
        // 앞에 넣은 쓰기가 끝날 때까지 기다린다.
        read(DraftKey.review("none"))
    }

    // 입력하는 동안처럼 여러 번 저장하고 화면이 사라진다.
    private fun <T : Draft> DraftStore.leave(key: DraftKey<T>, draftOf: (text: String) -> T) {
        val session = open(key)
        repeat(5) { index -> session.save(draftOf("$MARKER $index")) }
        session.release()
    }

    private companion object {
        const val TEST_DATABASE = "draft-test.db"
        const val COPY_DATABASE = "draft-test-copy.db"
        const val MARKER = "leftover-draft-text"
    }
}

internal fun quoteDraft(text: String, bookId: String? = null) = QuoteSaveDraft(
    source = QuoteSaveSource(listOf("인식한 문장"), bookId, page = null),
    quotes = listOf(QuoteEntryDraft(id = "draft-quote", text = text, thought = "")),
    page = "",
    bookId = bookId,
)
