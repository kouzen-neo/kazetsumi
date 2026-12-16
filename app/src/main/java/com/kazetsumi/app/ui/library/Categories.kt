package com.kazetsumi.app.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryStore

/** Built-in categories with their labels; custom categories are stored and shown by name. */
internal val BUILT_IN_CATEGORIES =
    listOf(
        LibraryStore.CATEGORY_READING to R.string.category_reading,
        LibraryStore.CATEGORY_TO_TRANSLATE to R.string.category_to_translate,
        LibraryStore.CATEGORY_COMPLETED to R.string.category_completed,
    )

/** Label of a stored category value. */
@Composable
internal fun categoryLabel(category: String): String =
    BUILT_IN_CATEGORIES.firstOrNull { it.first == category }?.let { stringResource(it.second) } ?: category

/** True when [name] can be used for a new custom category. */
internal fun isValidCustomCategory(
    name: String,
    existing: List<String>,
): Boolean {
    val clean = name.trim()
    return clean.isNotEmpty() && clean !in existing && BUILT_IN_CATEGORIES.none { it.first == clean }
}
