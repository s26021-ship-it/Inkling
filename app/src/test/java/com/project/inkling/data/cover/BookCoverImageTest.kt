package com.project.inkling.data.cover

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class BookCoverImageTest {
    private val directory = File("covers")

    @Test
    fun savedFile_isReadFirst_andTheLibraryIsTheFallback() {
        assertEquals(
            listOf(File(directory, FILE_NAME), "https://www.nl.go.kr/a.jpg"),
            BookCoverImage.Stored(FILE_NAME, "http://www.nl.go.kr/a.jpg").sourcesIn(directory),
        )
        assertEquals(
            listOf("https://www.nl.go.kr/a.jpg"),
            BookCoverImage.Library("https://www.nl.go.kr/a.jpg").sourcesIn(directory),
        )
    }

    @Test
    fun namesAndAddressesThatAreNotAllowed_areSkipped() {
        assertEquals(
            listOf("https://nl.go.kr/a.jpg"),
            BookCoverImage.Stored("../a.jpg", "https://nl.go.kr/a.jpg").sourcesIn(directory),
        )
        assertEquals(
            emptyList<Any>(),
            BookCoverImage.Stored("../a.jpg", "https://example.com/a.jpg").sourcesIn(directory),
        )
    }

    @Test
    fun kakaoThumbnail_isShown_withItsQuery() {
        val thumbnail = "https://search1.kakaocdn.net/thumb/?fname=a"

        assertEquals(listOf(thumbnail), BookCoverImage.Library(thumbnail).sourcesIn(directory))
    }

    private companion object {
        const val FILE_NAME = "00000000-0000-0000-0000-000000000000.jpg"
    }
}
