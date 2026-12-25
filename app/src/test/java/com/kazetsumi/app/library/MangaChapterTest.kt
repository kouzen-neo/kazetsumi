package com.kazetsumi.app.library

import org.junit.Assert.assertEquals
import org.junit.Test

class MangaChapterTest {
    private fun online(number: String) = MangaChapter(url = "u$number", label = "Chapter $number", number = number)

    private fun local(number: String) = LibraryChapter(url = "u$number", label = "Chapter $number")

    @Test
    fun downloadsAreAttachedToTheSiteList() {
        val merged = MangaChapter.merge(listOf(online("3"), online("2"), online("1")), listOf(local("2")))
        assertEquals(listOf("u3", "u2", "u1"), merged.map { it.url })
        assertEquals(listOf(false, true, false), merged.map { it.isDownloaded })
    }

    @Test
    fun downloadsTheSiteDroppedKeepTheirPlace() {
        val merged = MangaChapter.merge(listOf(online("10"), online("8")), listOf(local("9"), local("8"), local("1")))
        assertEquals(listOf("u10", "u9", "u8", "u1"), merged.map { it.url })
        assertEquals("9", merged[1].number)
    }

    @Test
    fun withoutASiteListDownloadsStayInLibraryOrder() {
        val volumes = listOf("Vol. 2 · Chapter 1", "Vol. 1 · Chapter 2", "Vol. 1 · Chapter 1").map { LibraryChapter(url = it, label = it) }
        assertEquals(volumes.map { it.url }, MangaChapter.merge(emptyList(), volumes).map { it.url })
    }
}
