package com.project.inkling.data.draft

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.DeviceCurrentTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
        context.deleteDatabase(TEST_DATABASE)
    }

    @After
    fun tearDown() {
        scope.cancel()
        context.deleteDatabase(TEST_DATABASE)
    }

    private fun <T> withDatabase(block: suspend (DraftDatabase) -> T): T {
        val database =
            Room.databaseBuilder(context, DraftDatabase::class.java, TEST_DATABASE).build()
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

    private companion object {
        const val TEST_DATABASE = "draft-test.db"
    }
}

internal fun quoteDraft(text: String, bookId: String? = null) = QuoteSaveDraft(
    source = QuoteSaveSource(listOf("인식한 문장"), bookId, page = null),
    quotes = listOf(QuoteEntryDraft(id = "draft-quote", text = text, thought = "")),
    page = "",
    bookId = bookId,
)
