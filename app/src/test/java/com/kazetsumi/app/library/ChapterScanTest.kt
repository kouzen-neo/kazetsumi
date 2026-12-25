package com.kazetsumi.app.library

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterScanTest {
    private fun chapters(vararg urls: String) = urls.map { ChapterUpdate(url = it, label = it.uppercase()) }

    @Test
    fun firstCheckOnlySetsTheBaseline() {
        val result = ChapterScan.apply(LibraryManga(bookmarked = true), chapters("c2", "c1"), now = 10)
        assertEquals(emptySet<String>(), result.newUrls)
        assertEquals(setOf("c1", "c2"), result.manga.knownChapterUrls)
        assertEquals(emptyList<ChapterUpdate>(), result.manga.updates)
    }

    @Test
    fun laterChecksKeepNewChaptersInFront() {
        val known = LibraryManga(knownChapterUrls = setOf("c1"), updates = listOf(ChapterUpdate("c1", foundAt = 5)), newChaptersCount = 1)
        val result = ChapterScan.apply(known, chapters("c3", "c2", "c1"), now = 10)
        assertEquals(setOf("c2", "c3"), result.newUrls)
        assertEquals(3, result.manga.newChaptersCount)
        assertEquals(listOf("c3" to 10L, "c2" to 10L, "c1" to 5L), result.manga.updates.map { it.url to it.foundAt })
        assertEquals(10L, result.manga.updatedAt)
    }

    @Test
    fun updatesAreLimited() {
        val latest = chapters(*Array(ChapterScan.MAX_UPDATES + 5) { "n$it" })
        val result = ChapterScan.apply(LibraryManga(knownChapterUrls = setOf("c1")), latest, now = 10)
        assertEquals(ChapterScan.MAX_UPDATES, result.manga.updates.size)
        assertEquals(latest.size, result.newUrls.size)
    }

    @Test
    fun feedShowsTheLatestCheckFirstAndCountsUnseen() {
        val library =
            listOf(
                LibraryManga(key = "a", updates = listOf(ChapterUpdate("a2", foundAt = 5), ChapterUpdate("a1", foundAt = 5))),
                LibraryManga(key = "b", updates = listOf(ChapterUpdate("b1", foundAt = 9))),
            )
        assertEquals(listOf("b1", "a2", "a1"), UpdateFeed.of(library).map { it.update.url })
        assertEquals(1, UpdateFeed.unseenCount(library, readUrls = emptySet(), seenAt = 5))
        assertEquals(2, UpdateFeed.unseenCount(library, readUrls = setOf("a1"), seenAt = 0))
    }
}
