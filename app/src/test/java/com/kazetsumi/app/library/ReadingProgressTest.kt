package com.kazetsumi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingProgressTest {
    private fun chapter(
        number: String,
        downloaded: Boolean = false,
        language: String = "en",
        url: String = "c$number",
    ) = MangaChapter(url, "C$number", number, language, local = if (downloaded) LibraryChapter(url = url) else null)

    private val chapters = listOf(chapter("3"), chapter("2"), chapter("1"))

    private fun continueUrl(
        list: List<MangaChapter>,
        lastRead: String = "",
        read: Set<String> = emptySet(),
    ) = ReadingProgress.continueTarget(list, lastRead) { it in read }?.url

    @Test
    fun continueOpensUnfinishedLastChapter() {
        assertEquals("c2", continueUrl(chapters, lastRead = "c2"))
    }

    @Test
    fun continueMovesToNextUnreadAfterFinishedChapter() {
        assertEquals("c2", continueUrl(chapters, lastRead = "c1", read = setOf("c1")))
        assertEquals("c3", continueUrl(chapters, read = setOf("c1", "c2")))
    }

    @Test
    fun continueStartsWithTheOldestChapter() {
        assertEquals("c1", continueUrl(chapters))
    }

    @Test
    fun continuePrefersDownloadsWhenNothingWasOpened() {
        assertEquals("c2", continueUrl(listOf(chapter("3"), chapter("2", downloaded = true), chapter("1"))))
    }

    @Test
    fun continueKeepsAChapterThatIsNotListed() {
        assertEquals("online", continueUrl(chapters, lastRead = "online"))
    }

    @Test
    fun continueSkipsOtherLanguagesAndCopiesOfReadChapters() {
        val list =
            listOf(
                chapter("3", language = "en"),
                chapter("2", language = "es", url = "es2"),
                chapter("1", language = "en", url = "other-group"),
                chapter("1", language = "en"),
            )
        assertEquals("c3", continueUrl(list, lastRead = "c1", read = setOf("c1")))
        assertNull(continueUrl(list))
    }

    @Test
    fun continueIsNullWhenEverythingIsRead() {
        assertNull(continueUrl(chapters, lastRead = "c3", read = setOf("c1", "c2", "c3")))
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
