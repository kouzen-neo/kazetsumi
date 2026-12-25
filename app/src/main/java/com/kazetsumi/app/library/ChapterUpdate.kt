package com.kazetsumi.app.library

/** A chapter found by an update check, kept with its manga for the Updates page. */
data class ChapterUpdate(
    val url: String = "",
    val label: String = "",
    val language: String = "",
    /** When the check found it, UTC epoch milliseconds. */
    val foundAt: Long = 0L,
)

/** One line of the Updates page. */
data class UpdateItem(
    val manga: LibraryManga,
    val update: ChapterUpdate,
) {
    val local get() = manga.chapters.firstOrNull { it.url == update.url }
}

object UpdateFeed {
    /** Every found chapter in the Library, latest check first; one check keeps the site's order. */
    fun of(library: List<LibraryManga>): List<UpdateItem> =
        library
            .flatMap { manga -> manga.updates.map { UpdateItem(manga, it) } }
            .sortedByDescending { it.update.foundAt }

    /** Found chapters after [seenAt] that are not read yet, for the badge. */
    fun unseenCount(
        library: List<LibraryManga>,
        readUrls: Set<String>,
        seenAt: Long,
    ): Int = library.sumOf { manga -> manga.updates.count { it.foundAt > seenAt && it.url !in readUrls } }
}
