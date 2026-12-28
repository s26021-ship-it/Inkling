package com.project.inkling.data.cover

import com.project.inkling.data.repository.CloseFixturesRule
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RoomCoverRecordsTest {
    @get:Rule
    val fixtures = CloseFixturesRule()

    private val fixture = RecordTestFixture()
    private val books = fixture.books
    private val records = RoomCoverRecords(fixture.database)

    @Test
    fun coverFile_isSavedOnlyForTheSameCover_withoutTouchingUpdatedAt() = runBlocking<Unit> {
        books.addBook(sampleNewBook("책").copy(coverUrl = "url"))
        val before = books.getBook("책")!!

        assertFalse(records.saveFile("책", "다른 주소", "a.jpg"))
        assertFalse(records.saveFile("없는 책", "url", "a.jpg"))
        assertNull(books.getBook("책")!!.coverFile)

        assertTrue(records.saveFile("책", "url", "a.jpg"))
        assertEquals(before.copy(coverFile = "a.jpg"), books.getBook("책"))
        assertEquals(listOf(BookCoverRecord("책", "url", "a.jpg")), records.readAll())
    }
}
