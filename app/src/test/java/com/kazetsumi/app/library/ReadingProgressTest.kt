package com.kazetsumi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingProgressTest {
    private val chapters = listOf("c3", "c2", "c1").map { LibraryChapter(url = it, label = it.uppercase()) }

    @Test
    fun continueOpensUnfinishedLastChapter() {
        val manga = LibraryManga(chapters = chapters, lastReadChapterUrl = "c2", lastReadPage = 4)
        val target = ReadingProgress.continueTarget(manga, emptySet())
        assertEquals("c2", target?.chapterUrl)
        assertEquals("C2", target?.label)
    }

    @Test
    fun continueMovesToNextUnreadAfterFinishedChapter() {
        val manga = LibraryManga(chapters = chapters, lastReadChapterUrl = "c1")
        assertEquals("c2", ReadingProgress.continueTarget(manga, setOf("c1"))?.chapterUrl)
    }

    @Test
    fun continueStartsWithOldestUnreadWhenNothingWasOpened() {
        val manga = LibraryManga(chapters = chapters)
        assertEquals("c1", ReadingProgress.continueTarget(manga, emptySet())?.chapterUrl)
    }

    @Test
    fun continueKeepsOnlineChapterWithoutLocalFiles() {
        val manga = LibraryManga(chapters = chapters, lastReadChapterUrl = "online")
        val target = ReadingProgress.continueTarget(manga, emptySet())
        assertEquals("online", target?.chapterUrl)
        assertNull(target?.local)
    }

    @Test
    fun continueIsNullWhenEverythingIsRead() {
        val manga = LibraryManga(chapters = chapters, lastReadChapterUrl = "c3")
        assertNull(ReadingProgress.continueTarget(manga, setOf("c1", "c2", "c3")))
    }

    @Test
    fun upToAndIncludingTakesOlderChapters() {
        assertEquals(listOf("c2", "c1"), ReadingProgress.upToAndIncluding(listOf("c3", "c2", "c1"), "c2"))
        assertEquals(emptyList<String>(), ReadingProgress.upToAndIncluding(listOf("c3"), "x"))
    }

    @Test
    fun nextUnreadContinuesAfterNewestReadAndSkipsDownloads() {
        val newestFirst = (10 downTo 1).map { "c$it" }
        val next =
            ReadingProgress.nextUnread(
                newestFirst,
                isRead = { it in setOf("c1", "c2", "c4") },
                isDownloaded = { it == "c5" },
                count = 3,
            )
        assertEquals(listOf("c6", "c7", "c8"), next)
    }
}
