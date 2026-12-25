package com.kazetsumi.app.library

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.zip.ZipFile

class ChapterFilesTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun entryNamesKeepNamesThatAreAlreadyInOrder() {
        val names = listOf("001.jpg", "002.jpg", "003.jpg")
        assertEquals(names, ChapterFiles.entryNames(names))
    }

    /** Chapters read from CBZ or PDF files all have pages named page-0001, page-0002, and so on. */
    @Test
    fun mergedCbzSortsInReadingOrder() {
        val pages =
            listOf("one" to 2, "two" to 3).flatMap { (chapter, count) ->
                val folder = temp.newFolder(chapter)
                (1..count).map { page -> folder.resolve("page-000$page.jpg").apply { writeText("$chapter-$page") } }
            }
        val cbz = runBlocking { ChapterFiles.exportCbzFromFiles(pages, temp.root.resolve("volume.cbz")) }
        val sorted =
            ZipFile(cbz).use { zip ->
                zip
                    .entries()
                    .toList()
                    .sortedBy { it.name }
                    .map { zip.getInputStream(it).reader().readText() }
            }
        assertEquals(listOf("one-1", "one-2", "two-1", "two-2", "two-3"), sorted)
    }
}
