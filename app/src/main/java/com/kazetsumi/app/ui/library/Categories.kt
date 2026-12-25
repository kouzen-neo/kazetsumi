package com.kazetsumi.app.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryStore

/** Built-in categories, offered for every manga. */
internal val BUILT_IN_CATEGORIES = listOf(LibraryStore.CATEGORY_READING, LibraryStore.CATEGORY_COMPLETED)

/** Labels of stored values that are not shown by name; also covers one that is no longer offered. */
private val CATEGORY_LABELS =
    mapOf(
        LibraryStore.CATEGORY_READING to R.string.category_reading,
        LibraryStore.CATEGORY_COMPLETED to R.string.category_completed,
        LibraryStore.CATEGORY_TO_TRANSLATE to R.string.category_to_translate,
    )

/** Categories to choose from: built-in, [custom], and any other value still [used] in the Library. */
internal fun categoryOptions(
    custom: List<String>,
    used: Set<String>,
): List<String> {
    val offered = BUILT_IN_CATEGORIES + custom
    return offered + (used - offered.toSet() - LibraryStore.CATEGORY_NONE).sorted()
}

/** Label of a stored category value. */
@Composable
internal fun categoryLabel(category: String): String = CATEGORY_LABELS[category]?.let { stringResource(it) } ?: category

/** True when [name] can be used for a new custom category. */
internal fun isValidCustomCategory(
    name: String,
    existing: List<String>,
): Boolean {
    val clean = name.trim()
    return clean.isNotEmpty() && clean !in existing && clean !in CATEGORY_LABELS
}
