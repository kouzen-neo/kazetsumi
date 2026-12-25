package com.kazetsumi.app.ui.manga

import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.MangaChapter
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterViewTest {
    private val chapters =
        MangaChapter.merge(
            listOf("3", "2", "1").map { MangaChapter(url = it, label = "Chapter $it", number = it) },
            listOf(LibraryChapter(url = "1", label = "Chapter 1"), LibraryChapter(url = "2", label = "Chapter 2")),
        )

    private fun shown(view: ChapterView) = chapters.shownIn(view) { it == "1" }.map { it.url }

    @Test
    fun orderAndFiltersCombine() {
        assertEquals(listOf("3", "2", "1"), shown(ChapterView(oldestFirst = false, hideRead = false, downloadedOnly = false)))
        assertEquals(listOf("2", "3"), shown(ChapterView(oldestFirst = true, hideRead = true, downloadedOnly = false)))
        assertEquals(listOf("2"), shown(ChapterView(oldestFirst = false, hideRead = true, downloadedOnly = true)))
    }
}
