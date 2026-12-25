package com.kazetsumi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamesTest {
    private val longTitle = "I Was Reincarnated as the Seventh Prince So I Can Take My Time Perfecting My Magical Ability"

    @Test
    fun safeFallsBackOnBlankInput() {
        assertEquals("chapter", FileNames.safe("   ...  ", "chapter"))
    }

    @Test
    fun safeReplacesSeparatorsAndNeverSplitsACharacter() {
        assertEquals("a_b_c", FileNames.safe("a/b:c", "x"))
        // U+20BB7 takes two chars; cutting between them would leave an invalid name.
        assertEquals("ab", FileNames.safe("ab\uD842\uDFB7", "x", maxLength = 3))
    }

    @Test
    fun exportNamesKeepTheChapterOfALongTitle() {
        val names = FileNames.exportNames(longTitle, listOf("Chapter 1", "Chapter 2"))
        assertTrue(names[0].endsWith(" Chapter 1"))
        assertTrue(names[1].endsWith(" Chapter 2"))
        assertTrue(names.all { it.length <= FileNames.MAX_LENGTH })
    }

    @Test
    fun exportNamesNumberChaptersWithTheSameLabel() {
        assertEquals(
            listOf("Title Chapter 5", "Title Chapter 5 (2)", "Title Chapter 5 (3)"),
            FileNames.exportNames("Title", List(3) { "Chapter 5" }),
        )
    }

    @Test
    fun exportNamesWorkWithoutATitle() {
        assertEquals(listOf("Chapter 1"), FileNames.exportNames("", listOf("Chapter 1")))
    }
}
