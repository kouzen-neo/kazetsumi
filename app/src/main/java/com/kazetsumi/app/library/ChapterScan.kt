package com.kazetsumi.app.library

/** Finds the chapters an update check had not seen before. */
object ChapterScan {
    /** Found chapters kept per manga for the Updates page. */
    const val MAX_UPDATES = 50

    data class Result(
        val manga: LibraryManga,
        val newUrls: Set<String>,
    )

    /** Compares [latest] (newest first) with what [manga] knew; the first check only sets the baseline. */
    fun apply(
        manga: LibraryManga,
        latest: List<ChapterUpdate>,
        now: Long,
    ): Result {
        val latestUrls = latest.map { it.url }.toSet()
        val baseline = manga.knownChapterUrls + manga.chapters.map { it.url } + manga.readChapters
        if (baseline.isEmpty()) return Result(manga.copy(knownChapterUrls = latestUrls), emptySet())
        val fresh = latest.filter { it.url !in baseline }.distinctBy { it.url }
        val updated =
            manga.copy(
                knownChapterUrls = baseline + latestUrls,
                newChaptersCount = manga.newChaptersCount + fresh.size,
                updates = (fresh.map { it.copy(foundAt = now) } + manga.updates).take(MAX_UPDATES),
                updatedAt = if (fresh.isNotEmpty()) now else manga.updatedAt,
            )
        return Result(updated, fresh.map { it.url }.toSet())
    }
}
