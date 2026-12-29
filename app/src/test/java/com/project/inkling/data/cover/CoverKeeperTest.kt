package com.project.inkling.data.cover

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoverKeeperTest {
    private val shelf = MutableStateFlow(emptyList<BookCoverRecord>())
    private val files = FakeCoverFiles()
    private val requests = mutableListOf<String>()
    private var isReadFailing = false
    private var fetch: suspend (String) -> ByteArray? = { byteArrayOf(1) }
    private val firstScreen = CompletableDeferred(Unit)

    private val records = object : CoverRecords {
        override fun observeAll(): Flow<List<BookCoverRecord>> = shelf

        override suspend fun readAll(): List<BookCoverRecord> {
            if (isReadFailing) throw IOException()
            return shelf.value
        }

        override suspend fun saveFile(
            bookId: String,
            coverUrl: String,
            coverFile: String,
        ): Boolean {
            val book = shelf.value.find { it.bookId == bookId && it.coverUrl == coverUrl }
                ?: return false
            shelf.update { covers -> covers - book + book.copy(coverFile = coverFile) }
            return true
        }
    }

    private fun TestScope.startKeeper(
        coverRecords: CoverRecords = records,
        awaitFirstScreen: suspend () -> Unit = firstScreen::await,
    ) = CoverKeeper(
        coverRecords = coverRecords,
        coverSource = { url ->
            requests += url
            fetch(url)
        },
        coverShrinker = { image ->
            if (image.contentEquals(HUGE_IMAGE)) throw OutOfMemoryError()
            image.takeIf { it.isNotEmpty() }
        },
        coverFiles = files,
        applicationScope = backgroundScope,
        fileDispatcher = StandardTestDispatcher(testScheduler),
        awaitFirstScreen = awaitFirstScreen,
    ).also { keeper ->
        keeper.start()
        runCurrent()
    }

    private fun book(id: String, url: String? = "url-$id", file: String? = null) =
        BookCoverRecord(id, url, file)

    @Test
    fun missingCovers_areFetchedOnce_andOthersAreLeft() = runTest {
        files.names += "have"
        shelf.value = listOf(
            book("a"),
            book("color", url = null),
            book("have", file = "have"),
            // 자동 백업에서 복원하면 이름만 있다.
            book("restored", file = "lost"),
        )
        startKeeper()

        assertEquals(listOf("url-a", "url-restored"), requests)
        assertEquals(setOf("have", "new-1", "new-2"), files.names)

        shelf.update { it + book("b") }
        runCurrent()
        assertEquals("url-b", requests.last())
        assertEquals(3, requests.size)
    }

    @Test
    fun failures_doNotStopOthers_andAreNotRepeatedInThisRun() = runTest {
        fetch = { url ->
            when (url) {
                "url-null" -> null
                "url-broken" -> byteArrayOf()
                "url-huge" -> HUGE_IMAGE
                "url-throw" -> throw IllegalStateException()
                else -> byteArrayOf(1)
            }
        }
        shelf.value = listOf("null", "broken", "huge", "throw", "ok").map { book(it) }
        startKeeper()
        assertEquals(5, requests.size)
        assertEquals(setOf("new-1"), files.names)

        shelf.update { it + book("later") }
        runCurrent()
        assertEquals(6, requests.size)

        // 다음에 앱을 켜면 다시 받는다.
        requests.clear()
        startKeeper()
        assertEquals(
            setOf("url-null", "url-broken", "url-huge", "url-throw"),
            requests.toSet(),
        )
    }

    @Test
    fun bookChangedWhileFetching_leavesNoFile() = runTest {
        fetch = {
            shelf.value = listOf(book("a", url = null))
            byteArrayOf(1)
        }
        shelf.value = listOf(book("a"))
        startKeeper()

        assertEquals(emptySet<String>(), files.names)
        assertEquals(listOf(book("a", url = null)), shelf.value)
    }

    @Test
    fun deletedBooks_areNotRequested_evenInTheMiddleOfARun() = runTest {
        fetch = {
            shelf.value = emptyList()
            byteArrayOf(1)
        }
        shelf.value = listOf(book("a"), book("b"), book("c"))
        startKeeper()

        assertEquals(listOf("url-a"), requests)
        assertEquals(emptySet<String>(), files.names)
    }

    @Test
    fun unusedFiles_areDeleted_butNotWhenTheShelfCannotBeRead() = runTest {
        files.names += listOf("used", "unused", "left.part")
        shelf.value = listOf(book("a", file = "used"))
        isReadFailing = true
        startKeeper()
        assertEquals(3, files.names.size)

        isReadFailing = false
        shelf.update { it + book("color", url = null) }
        runCurrent()
        assertEquals(setOf("used"), files.names)
    }

    @Test
    fun nothingHappens_beforeTheFirstScreen() = runTest {
        val screen = CompletableDeferred<Unit>()
        shelf.value = listOf(book("a"))
        startKeeper(awaitFirstScreen = screen::await)
        assertEquals(emptyList<String>(), requests)

        screen.complete(Unit)
        runCurrent()
        assertEquals(listOf("url-a"), requests)
    }

    @Test
    fun failingObservation_doesNotReachTheScope() = runTest {
        val failingRecords = object : CoverRecords by records {
            override fun observeAll(): Flow<List<BookCoverRecord>> = flow { throw IOException() }
        }

        startKeeper(coverRecords = failingRecords)
        // 예외가 scope까지 올라갔다면 runTest가 실패한다.
        assertTrue(requests.isEmpty())
    }

    @Test
    fun stoppedKeeper_doesNothing() = runTest {
        val keeper = startKeeper()
        keeper.stop()
        shelf.value = listOf(book("a"))
        runCurrent()

        assertEquals(emptyList<String>(), requests)
    }

    @Test
    fun kakaoThumbnail_isSavedOnTheDevice_andNotFetchedAgain() = runTest {
        val thumbnail = "https://search1.kakaocdn.net/thumb/?fname=a"
        shelf.value = listOf(book("kakao", url = thumbnail))

        startKeeper()
        runCurrent()

        assertEquals(listOf(thumbnail), requests)
        assertNotNull(shelf.value.single().coverFile)
    }
}

private val HUGE_IMAGE = byteArrayOf(9, 9)

private class FakeCoverFiles : CoverFiles {
    val names = mutableSetOf<String>()
    private var savedCount = 0

    override fun exists(fileName: String) = fileName in names

    override fun save(image: ByteArray): String = "new-${++savedCount}".also { names += it }

    override fun list() = names.toList()

    override fun delete(fileName: String) {
        names -= fileName
    }

}
