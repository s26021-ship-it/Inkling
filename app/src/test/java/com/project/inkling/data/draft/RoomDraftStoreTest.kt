package com.project.inkling.data.draft

import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.domain.ReadingStatus
import java.time.LocalDate
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomDraftStoreTest {
    private val dao = FakeDraftDao()
    private val time = FakeCurrentTime()

    /** 앱을 다시 켜면 열려 있던 화면이 없다. */
    private fun TestScope.restartedStore() = memoryDraftStore(time, dao)

    private suspend fun TestScope.storedText(): String? =
        restartedStore().read(DraftKey.QuoteSave)?.quotes?.single()?.text

    @Test
    fun savedDraft_isReadAfterRestart() = runTest {
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글", bookId = "a"))

        assertEquals(
            quoteSaveDraft("쓰던 글", bookId = "a"),
            restartedStore().read(DraftKey.QuoteSave),
        )
        assertNull(restartedStore().read(DraftKey.DirectInput))
    }

    @Test
    fun reviews_areKeptPerBook() = runTest {
        val store = restartedStore()
        store.open(DraftKey.review("a")).save(reviewDraft("a", "가"))
        store.open(DraftKey.review("b")).save(reviewDraft("b", "나"))

        val restarted = restartedStore()
        assertEquals("가", restarted.read(DraftKey.review("a"))?.written?.review)
        assertEquals("나", restarted.read(DraftKey.review("b"))?.written?.review)
    }

    @Test
    fun lateSaveAfterDiscard_doesNotReviveDraft() = runTest {
        val session = restartedStore().open(DraftKey.QuoteSave)
        session.save(quoteSaveDraft("쓰던 글"))

        session.discard()
        session.save(quoteSaveDraft("늦은 글"))

        assertNull(storedText())
    }

    @Test
    fun release_keepsDraft_andLateDiscardStillDeletesIt() = runTest {
        val session = restartedStore().open(DraftKey.QuoteSave)
        session.save(quoteSaveDraft("쓰던 글"))

        session.release()
        session.save(quoteSaveDraft("늦은 글"))
        assertEquals("쓰던 글", storedText())

        // 저장이 끝나기 전에 화면이 사라진 경우다.
        session.discard()
        assertNull(storedText())
    }

    @Test
    fun continuedDraft_discardedAfterRelease_isDeleted() = runTest {
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글"))
        val session = restartedStore().open(DraftKey.QuoteSave)
        session.save(session.read())

        session.release()
        session.discard()

        assertNull(storedText())
    }

    @Test
    fun clearAll_deletesEverything_andBlocksOpenScreens() = runTest {
        val store = restartedStore()
        val session = store.open(DraftKey.QuoteSave)
        session.save(quoteSaveDraft("쓰던 글"))
        store.open(DraftKey.review("a")).save(reviewDraft("a", "감상"))

        assertTrue(store.clearAll())
        session.save(quoteSaveDraft("늦은 글"))
        session.release()

        assertTrue(dao.rows.isEmpty())
        // 그 뒤에 연 화면은 다시 저장한다.
        store.open(DraftKey.QuoteSave).save(quoteSaveDraft("새 글"))
        assertEquals("새 글", storedText())
    }

    @Test
    fun twoScreensWithSameKey_onlyNewestIsSaved_thenLowerIsSavedAgain() = runTest {
        val store = restartedStore()
        val lower = store.open(DraftKey.QuoteSave)
        lower.save(quoteSaveDraft("아래"))
        val upper = store.open(DraftKey.QuoteSave)

        assertNull(upper.read())
        upper.save(quoteSaveDraft("위"))
        lower.save(quoteSaveDraft("아래 고침"))
        assertEquals("위", storedText())

        upper.discard()
        assertEquals("아래 고침", storedText())
        lower.save(quoteSaveDraft("아래 또 고침"))
        assertEquals("아래 또 고침", storedText())
    }

    @Test
    fun upperScreenEmptied_lowerIsSavedAgain() = runTest {
        val store = restartedStore()
        store.open(DraftKey.QuoteSave).save(quoteSaveDraft("아래"))
        val upper = store.open(DraftKey.QuoteSave)
        upper.save(quoteSaveDraft("위"))

        upper.save(null)
        assertEquals("아래", storedText())

        upper.release()
        assertEquals("아래", storedText())
    }

    @Test
    fun emptyUpperScreen_keepsLowerDraft() = runTest {
        val store = restartedStore()
        val lower = store.open(DraftKey.QuoteSave)
        lower.save(quoteSaveDraft("아래"))

        store.open(DraftKey.QuoteSave).save(null)
        assertEquals("아래", storedText())
        assertEquals(1, dao.writeCount)

        lower.save(quoteSaveDraft("아래 고침"))
        assertEquals("아래 고침", storedText())
    }

    @Test
    fun emptyUpperScreen_doesNotDeleteDraftNobodyRead() = runTest {
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글"))
        val store = restartedStore()
        store.open(DraftKey.QuoteSave)
        val upper = store.open(DraftKey.QuoteSave)

        assertNull(upper.read())
        upper.save(null)

        assertEquals("쓰던 글", storedText())
    }

    @Test
    fun emptyDraftAfterFailedRead_keepsOldDraft_untilNewTextIsWritten() = runTest {
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글"))
        val session = restartedStore().open(DraftKey.QuoteSave)
        dao.isFailing = true
        assertNull(session.read())
        dao.isFailing = false

        session.save(null)
        assertEquals("쓰던 글", storedText())

        session.save(quoteSaveDraft("새 글"))
        session.save(null)
        assertNull(storedText())
    }

    @Test
    fun lowerScreenDiscarded_keepsUpperDraft() = runTest {
        val store = restartedStore()
        val lower = store.open(DraftKey.QuoteSave)
        lower.save(quoteSaveDraft("아래"))
        store.open(DraftKey.QuoteSave).save(quoteSaveDraft("위"))

        lower.discard()

        assertEquals("위", storedText())
    }

    @Test
    fun liveDraft_isNotOfferedDeletedOrCleanedUp() = runTest {
        val store = restartedStore()
        store.open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰는 중", bookId = "gone"))
        time.advanceBy(31.days)

        assertNull(store.read(DraftKey.QuoteSave))
        store.delete(DraftKey.QuoteSave)
        store.cleanUp { true }

        assertEquals(1, dao.rows.size)
    }

    @Test
    fun draft_isKeptForThirtyDays() = runTest {
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글"))

        time.advanceBy(30.days)
        restartedStore().cleanUp { false }
        assertEquals("쓰던 글", storedText())

        time.advanceBy(1.milliseconds)
        assertNull(storedText())
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun cleanUp_deletesExpiredDrafts() = runTest {
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글"))
        time.advanceBy(30.days + 1.milliseconds)

        restartedStore().cleanUp { false }

        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun savingUnchangedDraftAgain_doesNotExtendThirtyDays() = runTest {
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글"))
        time.advanceBy(20.days)
        val session = restartedStore().open(DraftKey.QuoteSave)

        session.save(session.read())

        time.advanceBy(11.days)
        assertNull(storedText())
    }

    @Test
    fun cleanUp_deletesOnlyDraftsOfMissingBooks() = runTest {
        val store = restartedStore()
        store.open(DraftKey.QuoteSave).save(quoteSaveDraft("지운 책", bookId = "gone"))
        store.open(DraftKey.review("gone")).save(reviewDraft("gone", "감상"))
        store.open(DraftKey.review("a")).save(reviewDraft("a", "감상"))
        store.open(DraftKey.DirectInput).save(quoteSaveDraft("책 없음"))

        restartedStore().cleanUp { bookId -> bookId == "gone" }

        assertEquals(setOf("review:a", "direct_input"), dao.rows.keys)
    }

    @Test
    fun brokenOrUnknownContent_isDeleted() = runTest {
        val intact = DraftEntity("quote_save", 1, "{", null, time.now().toEpochMilli())
        val noQuotes = """{"source":{"quotes":[],"bookId":null,"page":null},""" +
            """"quotes":[],"page":"","bookId":null}"""
        val brokenEntities = listOf(
            intact,
            intact.copy(content = "[]"),
            intact.copy(content = noQuotes),
            intact.copy(content = noQuotes, formatVersion = 2),
        )
        brokenEntities.forEach { entity ->
            dao.rows[entity.key] = entity

            assertNull(restartedStore().read(DraftKey.QuoteSave))
            assertTrue(dao.rows.isEmpty())
        }
    }

    @Test
    fun reviewWithImpossibleDate_isDeleted() = runTest {
        val key = DraftKey.review("a")
        val draft = reviewDraft("a", "감상")
        val lastDay = LocalDate.MAX.toEpochDay()
        val farthest = draft.copy(
            written = draft.written.copy(startDay = LocalDate.MIN.toEpochDay(), endDay = lastDay),
        )
        restartedStore().open(key).save(farthest)
        assertEquals(farthest, restartedStore().read(key))

        listOf(
            draft.written.copy(startDay = LocalDate.MIN.toEpochDay() - 1),
            draft.written.copy(endDay = lastDay + 1),
        ).forEach { written ->
            restartedStore().open(key).save(draft.copy(written = written))

            assertNull(restartedStore().read(key))
            assertTrue(dao.rows.isEmpty())
        }
    }

    @Test
    fun unknownFields_areIgnored() = runTest {
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글"))
        val stored = dao.rows.getValue("quote_save")
        dao.rows["quote_save"] =
            stored.copy(content = stored.content.replaceFirst("{", """{"later":1,"""))

        assertEquals("쓰던 글", storedText())
    }

    @Test
    fun databaseErrors_doNotReachTheScreen_andLaterSaveWorks() = runTest {
        val store = restartedStore()
        val session = store.open(DraftKey.QuoteSave)
        dao.isFailing = true

        assertNull(session.read())
        session.save(quoteSaveDraft("쓰던 글"))
        assertNull(store.read(DraftKey.DirectInput))
        store.delete(DraftKey.DirectInput)
        store.cleanUp { true }

        dao.isFailing = false
        // 내용이 그대로여도 앞에서 쓰지 못했으면 다시 쓴다.
        session.save(quoteSaveDraft("쓰던 글"))
        assertEquals("쓰던 글", storedText())
    }

    @Test
    fun clearAll_reportsFailure() = runTest {
        dao.isFailing = true

        assertFalse(restartedStore().clearAll())
    }

    @Test
    fun cancellationFromClosedDatabase_doesNotStopLaterWork() = runTest {
        val closingDao = object : DraftDao by dao {
            override suspend fun find(key: String): DraftEntity? = throw CancellationException()
        }
        val store = memoryDraftStore(time, closingDao)

        assertNull(store.read(DraftKey.QuoteSave))
        store.open(DraftKey.QuoteSave).save(quoteSaveDraft("쓰던 글"))

        assertEquals("쓰던 글", storedText())
    }

    @Test
    fun operations_runInOrder_whenDatabaseIsSlow() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slowDao = object : DraftDao by dao {
            override suspend fun upsert(draft: DraftEntity) {
                gate.await()
                dao.upsert(draft)
            }
        }
        val session = memoryDraftStore(time, slowDao).open(DraftKey.QuoteSave)

        session.save(quoteSaveDraft("늦게 써지는 글"))
        session.discard()
        gate.complete(Unit)

        assertEquals(1, dao.writeCount)
        assertNull(storedText())
    }

    @Test
    fun toString_hidesWrittenText() = runTest {
        val secret = "비밀"
        val review = ReviewValues(ReadingStatus.WANT, null, null, null, secret)
        val filledBook = FilledBookDraft(secret, secret, null, null, secret, null)
        val quote = QuoteEntryDraft("id", secret, secret)
        val source = QuoteSaveSource(listOf(secret), null, null)
        restartedStore().open(DraftKey.QuoteSave).save(quoteSaveDraft(secret))

        val entity = assertNotNullAndGet(dao.rows["quote_save"])
        listOf(
            quote,
            source,
            QuoteSaveDraft(source, listOf(quote), secret, null),
            filledBook,
            BookRegisterDraft("id", secret, secret, secret, secret, null, filledBook),
            review,
            ReviewDraft("a", review, review, false),
            entity,
        ).forEach { draft -> assertFalse(draft.toString().contains(secret)) }
        assertTrue(entity.content.contains(secret))
    }

    private fun <T : Any> assertNotNullAndGet(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
