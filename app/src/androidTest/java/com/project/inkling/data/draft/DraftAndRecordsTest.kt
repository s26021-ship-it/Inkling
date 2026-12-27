package com.project.inkling.data.draft

import com.project.inkling.data.repository.CloseFixturesRule
import com.project.inkling.data.repository.FixedRecordsProvider
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.deleteDatabaseFile
import com.project.inkling.data.repository.fileDatabase
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.domain.ReadingStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** 작성 중인 내용과 Room 기록이 함께 지워지고 남는 규칙. 앱의 inkling.db와 draft.db는 쓰지 않는다. */
class DraftAndRecordsTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    @Before
    @After
    fun deleteTestDatabase() = deleteDatabaseFile(TEST_DATABASE)

    @Test
    fun clearAllRecords_deletesEveryDraft_andBlocksLateSave() = runBlocking<Unit> {
        val fixture = fixtureWithQuote()
        val store = fixture.drafts
        val openScreen = store.open(DraftKey.QuoteSave)
        openScreen.save(quoteDraft("찍은 문장", "a"))
        store.leave(DraftKey.DirectInput, quoteDraft("직접 쓴 문장", "a"))
        store.leave(DraftKey.BookRegister, registerDraft)
        store.leave(DraftKey.review("a"), reviewDraft)

        fixture.records.clearAllRecords()
        openScreen.save(quoteDraft("늦은 글", "a"))
        openScreen.release()

        assertNull(store.read(DraftKey.QuoteSave))
        assertNull(store.read(DraftKey.DirectInput))
        assertNull(store.read(DraftKey.BookRegister))
        assertNull(store.read(DraftKey.review("a")))
        assertEquals(0, fixture.books.observeBookCount().first())
    }

    @Test
    fun clearAllRecords_failsAndKeepsRecords_whenDraftsAreNotDeleted() = runBlocking<Unit> {
        val drafts = RecordTestFixture().drafts
        val fixture = fixtureWithQuote(
            object : DraftStore by drafts {
                override suspend fun clearAll() = false
            },
        )

        assertThrows(IllegalStateException::class.java) {
            runBlocking { fixture.records.clearAllRecords() }
        }

        assertEquals(1, fixture.books.observeBookCount().first())
        assertEquals(1, fixture.quotes.observeQuoteCount().first())
    }

    /** 책이 메모리에만 있던 때에는 앱을 다시 켜면 직접 추가한 책의 내용이 지워졌다. */
    @Test
    fun cleanUpAfterRestart_keepsDraftsOfAddedBook_andDeletesDraftsOfDeletedBook() =
        runBlocking<Unit> {
            val draftDatabase = createInMemoryDraftDatabase()
            try {
                val first = fileFixture(draftDatabase)
                first.books.addBook(sampleNewBook("added"))
                first.drafts.leave(DraftKey.QuoteSave, quoteDraft("찍은 문장", "added"))
                first.drafts.leave(DraftKey.DirectInput, quoteDraft("직접 쓴 문장", "added"))
                first.close()

                val second = fileFixture(draftDatabase)
                second.cleanUpDrafts()
                assertNotNull(second.drafts.read(DraftKey.QuoteSave))
                assertNotNull(second.drafts.read(DraftKey.DirectInput))
                second.books.deleteBook("added")
                second.close()

                val third = fileFixture(draftDatabase)
                third.cleanUpDrafts()
                assertNull(third.drafts.read(DraftKey.QuoteSave))
                assertNull(third.drafts.read(DraftKey.DirectInput))
            } finally {
                RecordTestFixture.closeAll()
                draftDatabase.close()
            }
        }

    // 앱을 켤 때 하는 정리와 같다.
    private suspend fun RecordTestFixture.cleanUpDrafts() =
        drafts.cleanUp { bookId -> books.isMissing(bookId) }

    private suspend fun fixtureWithQuote(drafts: DraftStore? = null): RecordTestFixture {
        val fixture = RecordTestFixture(otherDrafts = drafts)
        fixture.books.addBook(sampleNewBook("a"))
        fixture.quotes.addQuotes("a", listOf(sampleNewQuote("1")))
        return fixture
    }

    private fun fileFixture(draftDatabase: DraftDatabase): RecordTestFixture {
        val provider = FixedRecordsProvider(InitialRecords())
        return RecordTestFixture(
            database = fileDatabase(TEST_DATABASE, provider),
            draftDatabase = draftDatabase,
        )
    }

    /** 화면이 내용을 남기고 사라진다. */
    private fun <T : Draft> DraftStore.leave(key: DraftKey<T>, draft: T) {
        val session = open(key)
        session.save(draft)
        session.release()
    }

    private companion object {
        const val TEST_DATABASE = "draft-records-test.db"
        val registerDraft = BookRegisterDraft("new", "쓰던 책", "저자", "", "", null, null)
        val savedReview = ReviewValues(ReadingStatus.WANT, null, null, null, null)
        val reviewDraft =
            ReviewDraft("a", savedReview, savedReview.copy(review = "쓰던 감상"), false)
    }
}
