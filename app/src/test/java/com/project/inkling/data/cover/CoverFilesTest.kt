package com.project.inkling.data.cover

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoverFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun savedCover_hasANewName_andNoPartFileRemains() {
        val directory = File(folder.root, "covers")
        val files = DirectoryCoverFiles(directory)

        val first = files.save(byteArrayOf(1, 2))!!
        val second = files.save(byteArrayOf(3))!!

        assertEquals(setOf(first, second), files.list().toSet())
        assertArrayEquals(byteArrayOf(1, 2), coverFileIn(directory, first)!!.readBytes())
        assertTrue(files.exists(first))

        files.delete(first)
        assertFalse(files.exists(first))
    }

    @Test
    fun namesTheAppDidNotMake_areNotPaths() {
        val outside = folder.newFile("outside.jpg")
        val directory = folder.newFolder("covers")
        val files = DirectoryCoverFiles(directory)

        listOf("../outside.jpg", outside.path, "", ".", "cover.jpg").forEach { name ->
            assertNull(name, coverFileIn(directory, name))
            assertFalse(name, files.exists(name))
            files.delete(name)
        }
        assertTrue(outside.exists())
        assertTrue(directory.exists())
    }

    @Test
    fun unwritableDirectory_isNotAnException() {
        val notADirectory = folder.newFile("covers")

        assertNull(DirectoryCoverFiles(notADirectory).save(byteArrayOf(1)))
        assertEquals(emptyList<String>(), DirectoryCoverFiles(notADirectory).list())
    }
}
