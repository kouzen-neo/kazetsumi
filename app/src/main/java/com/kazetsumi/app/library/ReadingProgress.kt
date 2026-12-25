package com.kazetsumi.app.library

/** Reading-order helpers. Chapter lists are newest first, as Library and the sources store them. */
object ReadingProgress {
    /**
     * The chapter to continue: the last opened one while it is unfinished, otherwise the next
     * unread one after it, otherwise the oldest downloaded unread one. A manga nobody started
     * begins at its oldest chapter, unless the list mixes languages and the choice is unclear.
     * Null when there is nothing left to read.
     */
    fun continueTarget(
        newestFirst: List<MangaChapter>,
        lastRead: String,
        isRead: (String) -> Boolean,
    ): MangaChapter? {
        val last = newestFirst.firstOrNull { it.url == lastRead }
        // The list may still be loading, or the site dropped the chapter; it can be opened by its link.
        if (last == null && lastRead.isNotEmpty() && !isRead(lastRead)) return MangaChapter(lastRead, label = "")
        if (last != null && !isRead(last.url)) return last
        val finished = last ?: newestFirst.firstOrNull { isRead(it.url) }
        val next = finished?.let { nextAfter(it, newestFirst, isRead) }
        val downloaded = newestFirst.lastOrNull { it.isDownloaded && !isRead(it.url) }
        val start = newestFirst.lastOrNull().takeIf { finished == null && newestFirst.distinctBy { it.language }.size == 1 }
        return next ?: downloaded ?: start
    }

    /** The first unread chapter newer than [finished] in its language, skipping other groups' copies of read chapters. */
    private fun nextAfter(
        finished: MangaChapter,
        newestFirst: List<MangaChapter>,
        isRead: (String) -> Boolean,
    ): MangaChapter? {
        val sameLanguage = newestFirst.filter { it.language == finished.language }
        val readNumbers = sameLanguage.filter { isRead(it.url) && it.number.isNotEmpty() }.map { it.number }.toSet()
        return sameLanguage
            .takeWhile { it.url != finished.url }
            .lastOrNull { !isRead(it.url) && it.number !in readNumbers }
    }

    /** [url] and every chapter older than it in a newest-first list; empty when [url] is not listed. */
    fun upToAndIncluding(
        newestFirst: List<String>,
        url: String,
    ): List<String> {
        val index = newestFirst.indexOf(url)
        return if (index < 0) emptyList() else newestFirst.drop(index)
    }

    /**
     * Up to [count] chapters to download next, oldest first: unread, not downloaded, and newer than
     * the newest chapter already read.
     */
    fun nextUnread(
        newestFirst: List<String>,
        isRead: (String) -> Boolean,
        isDownloaded: (String) -> Boolean,
        count: Int,
    ): List<String> {
        val oldestFirst = newestFirst.reversed()
        val start = oldestFirst.indexOfLast(isRead) + 1
        return oldestFirst
            .drop(start)
            .filter { !isRead(it) && !isDownloaded(it) }
            .take(count)
    }
}
