package com.kazetsumi.app.library

/** One chapter on the manga page: listed by the site, downloaded ([local] is set), or both. */
data class MangaChapter(
    val url: String,
    val label: String,
    /** Chapter number as the site writes it, for example "67.5"; empty when unknown. */
    val number: String = "",
    val language: String = "",
    val group: String = "",
    val pages: Int = 0,
    /** UTC epoch milliseconds, or 0 when the site gives no date. */
    val publishedAt: Long = 0L,
    val local: LibraryChapter? = null,
) {
    val isDownloaded get() = local != null

    companion object {
        fun of(chapter: LibraryChapter) =
            MangaChapter(
                url = chapter.url,
                label = chapter.label,
                number = ChapterOrder.numberOf(chapter.label),
                language = chapter.language,
                pages = chapter.pages,
                local = chapter,
            )

        /**
         * The site's list with each chapter's download attached, both newest first. Downloads the
         * site no longer lists stay in the list, placed by chapter number.
         */
        fun merge(
            online: List<MangaChapter>,
            downloaded: List<LibraryChapter>,
        ): List<MangaChapter> {
            if (online.isEmpty()) return downloaded.map(::of)
            val byUrl = downloaded.associateBy { it.url }
            val merged = online.distinctBy { it.url }.map { it.copy(local = byUrl[it.url]) }.toMutableList()
            val listed = merged.map { it.url }.toSet()
            downloaded.filterNot { it.url in listed }.map(::of).forEach { extra ->
                val number = extra.number.toBigDecimalOrNull()
                val older =
                    if (number ==
                        null
                    ) {
                        -1
                    } else {
                        merged.indexOfFirst { it.number.toBigDecimalOrNull()?.let { other -> other <= number } == true }
                    }
                merged.add(if (older < 0) merged.size else older, extra)
            }
            return merged
        }
    }
}
