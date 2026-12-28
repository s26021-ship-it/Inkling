package com.project.inkling.data.backup

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    private val file = BackupFile(
        format = "inkling-backup",
        version = 1,
        books = listOf(sampleBook("b1"), fullBook()),
        quotes = listOf(
            sampleQuote("q1", bookId = "b1"),
            sampleQuote("q2", bookId = "b2").copy(
                text = "줄\n바꿈 \"따옴표\" 😀",
                page = 12,
                thought = "생각",
                thoughtAt = 3,
            ),
        ),
        dailyPicks = listOf(BackupDailyPick("2026-12-23", "q1")),
    )

    @Test
    fun encodedFile_decodesToTheSameRecords() {
        assertEquals(DecodedBackup.Valid(file), BackupCodec.decode(BackupCodec.encode(file)))
    }

    @Test
    fun encodedFile_containsFormatAndVersionButNoEmptyValues() {
        val content = BackupCodec.encode(file).decodeToString()

        assertTrue(content.startsWith("""{"format":"inkling-backup","version":1,"""))
        assertFalse("null" in content)
    }

    @Test
    fun newerVersion_isReportedEvenWhenTheBodyIsDifferent() {
        assertEquals(
            DecodedBackup.NewerVersion,
            decode("""{"version":2,"shelves":{"a":[1]},"format":"inkling-backup"}"""),
        )
    }

    @Test
    fun otherOrBrokenContent_isInvalid() {
        val content = BackupCodec.encode(file).decodeToString()
        listOf(
            "",
            "안녕",
            "[]",
            "{}",
            """{"format":"inkling-backup"}""",
            """{"format":"other","version":1}""",
            """{"format":"other","version":2}""",
            """{"format":"inkling-backup","version":0}""",
            """{"format":"inkling-backup","version":"new"}""",
            """{"format":"inkling-backup","version":1}""",
            content.dropLast(1),
            "$content}",
            content.replace("\"createdAt\":1", "\"createdAt\":null"),
        ).forEach { broken -> assertEquals(broken, DecodedBackup.Invalid, decode(broken)) }
    }

    @Test
    fun tooManyRecords_areTooLargeInsteadOfInvalid() {
        val books = List(10_001) { index -> sampleBook("$index") }
        val largest = backupOf(books.dropLast(1))

        assertEquals(DecodedBackup.Valid(largest), BackupCodec.decode(BackupCodec.encode(largest)))
        assertEquals(
            DecodedBackup.TooLarge,
            BackupCodec.decode(BackupCodec.encode(backupOf(books))),
        )
    }

    @Test
    fun brokenUtf8_isInvalid() {
        val brokenBytes = ByteArrayOutputStream().apply {
            val content = BackupCodec.encode(file).decodeToString()
            write(content.substringBefore("따옴표").toByteArray())
            write(0xFF)
            write(content.substringAfter("따옴표").toByteArray())
        }.toByteArray()

        assertEquals(DecodedBackup.Invalid, BackupCodec.decode(brokenBytes))
    }

    @Test
    fun unknownKeys_areIgnored() {
        val content = BackupCodec.encode(file).decodeToString()
            .replaceFirst("{", """{"extra":[{}],""")

        assertEquals(DecodedBackup.Valid(file), decode(content))
    }

    private fun decode(content: String) = BackupCodec.decode(content.toByteArray())
}
