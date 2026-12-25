package com.project.inkling.widget

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShareCardCleanupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val now = 1_800_000_000_000L

    @Test
    fun appStart_keepsCardsMadeWithinAnHour() {
        card("recent.png", ageMinutes = 59)
        card("old.png", ageMinutes = 61)

        clear(known = null, current = setOf("a"))

        assertEquals(listOf("recent.png"), remaining())
    }

    @Test
    fun appStart_withoutQuotes_keepsRecentCards() {
        card("recent.png", ageMinutes = 1)

        clear(known = null, current = emptySet())

        assertEquals(listOf("recent.png"), remaining())
    }

    @Test
    fun quoteRemoved_deletesEveryCard() {
        card("recent.png", ageMinutes = 1)

        clear(known = setOf("a", "b"), current = setOf("a"))

        assertEquals(emptyList<String>(), remaining())
    }

    @Test
    fun allRecordsRemoved_deletesEveryCard() {
        card("recent.png", ageMinutes = 1)

        clear(known = setOf("a"), current = emptySet())

        assertEquals(emptyList<String>(), remaining())
    }

    @Test
    fun quoteAdded_keepsEveryCard() {
        card("old.png", ageMinutes = 120)

        clear(known = setOf("a"), current = setOf("a", "b"))

        assertEquals(listOf("old.png"), remaining())
    }

    private fun card(name: String, ageMinutes: Int) {
        val file = folder.newFile(name)
        check(file.setLastModified(now - ageMinutes * 60_000L))
    }

    private fun clear(known: Set<String>?, current: Set<String>) =
        clearShareCards(folder.root, known, current, now)

    private fun remaining(): List<String> = folder.root.list().orEmpty().sorted()
}
