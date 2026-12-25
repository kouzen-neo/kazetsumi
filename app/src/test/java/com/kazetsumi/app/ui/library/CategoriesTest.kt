package com.kazetsumi.app.ui.library

import com.kazetsumi.app.library.LibraryStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoriesTest {
    @Test
    fun toTranslateIsOnlyOfferedWhileInUse() {
        assertEquals(BUILT_IN_CATEGORIES + "Mine", categoryOptions(listOf("Mine"), setOf(LibraryStore.CATEGORY_READING)))
        assertEquals(
            BUILT_IN_CATEGORIES + "Mine" + LibraryStore.CATEGORY_TO_TRANSLATE,
            categoryOptions(listOf("Mine"), setOf(LibraryStore.CATEGORY_TO_TRANSLATE, LibraryStore.CATEGORY_NONE, "Mine")),
        )
    }

    @Test
    fun customNamesMustBeNew() {
        assertTrue(isValidCustomCategory("Weekend", listOf("Mine")))
        assertFalse(isValidCustomCategory(" Mine ", listOf("Mine")))
        assertFalse(isValidCustomCategory(LibraryStore.CATEGORY_TO_TRANSLATE, emptyList()))
        assertFalse(isValidCustomCategory("  ", emptyList()))
    }
}
