package com.kazetsumi.app.share

import com.kazetsumi.app.library.LibraryChapter
import org.junit.Assert.assertEquals
import org.junit.Test

class SaveActionsTest {
    @Test
    fun suggestedNamesAreValidFileNames() {
        val chapter = LibraryChapter(url = "u", label = "Chapter 1/2")
        assertEquals("Title Chapter 1_2.cbz", SaveActions.chapterFileName("Title", chapter, ExportFormat.CBZ))
        assertEquals("A_ B 3 chapters.pdf", SaveActions.volumeFileName("A: B", 3, ExportFormat.PDF))
    }
}
