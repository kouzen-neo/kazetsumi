package com.kazetsumi.app.library

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterOrderTest {
    /** Sorts [labels], given in the order they were downloaded, and returns them oldest first. */
    private fun readingOrder(vararg labels: String): List<String> {
        val chapters = labels.mapIndexed { index, label -> LibraryChapter(url = "$index", label = label, downloadedAt = index.toLong()) }
        val sorted = ChapterOrder.newestFirst(chapters)
        assertEquals("sorting twice changes nothing", sorted, ChapterOrder.newestFirst(sorted))
        assertEquals("the input order does not matter", sorted, ChapterOrder.newestFirst(chapters.reversed()))
        return sorted.reversed().map { it.label }
    }

    @Test
    fun numbersWinOverDownloadOrder() {
        assertEquals(
            listOf("Chapter 1", "Chapter 2: Rain", "Chapter 9.5", "Chapter 10"),
            readingOrder("Chapter 10", "Chapter 2: Rain", "Chapter 9.5", "Chapter 1"),
        )
    }

    @Test
    fun chaptersWithoutANumberStayAfterTheOneDownloadedBefore() {
        assertEquals(
            listOf("Prologue", "Chapter 1", "Extra", "Chapter 2"),
            readingOrder("Prologue", "Chapter 2", "Chapter 1", "Extra"),
        )
        assertEquals(listOf("Oneshot", "Afterword"), readingOrder("Oneshot", "Afterword"))
    }

    @Test
    fun volumesAreIgnoredWhileNumbersRunOn() {
        assertEquals(
            listOf("Vol. 1 · Chapter 1", "Chapter 2", "Vol. 2 · Chapter 3"),
            readingOrder("Vol. 2 · Chapter 3", "Vol. 1 · Chapter 1", "Chapter 2"),
        )
    }

    @Test
    fun volumesCountWhenEachStartsAtChapterOne() {
        assertEquals(
            listOf("Vol. 1 · Chapter 1", "Vol. 1 · Chapter 2", "Vol. 2 · Chapter 1", "Vol. 2 · Chapter 2", "Chapter 1"),
            readingOrder("Vol. 2 · Chapter 2", "Chapter 1", "Vol. 1 · Chapter 2", "Vol. 2 · Chapter 1", "Vol. 1 · Chapter 1"),
        )
    }
}
