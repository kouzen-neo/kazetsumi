package com.kazetsumi.app.library

/** The chapter a Continue reading button opens; [local] is set when it is downloaded. */
data class ContinueTarget(
    val chapterUrl: String,
    val label: String,
    val local: LibraryChapter?,
)

/** Reading-order helpers. Chapter lists are newest first, as Library and the sources store them. */
object ReadingProgress {
    /**
     * The chapter to continue: the last opened one while it is unfinished, otherwise the next
     * downloaded unread chapter after it, otherwise the oldest downloaded unread chapter.
     * Null when every downloaded chapter is read.
     */
    fun continueTarget(
        manga: LibraryManga,
        readUrls: Set<String>,
    ): ContinueTarget? {
        fun isRead(url: String) = url in readUrls || url in manga.readChapters
        val chapters = manga.chapters
        val last = manga.lastReadChapterUrl
        if (last.isNotEmpty()) {
            val lastLocal = chapters.firstOrNull { it.url == last }
            if (!isRead(last)) return ContinueTarget(last, lastLocal?.label.orEmpty(), lastLocal)
            val index = chapters.indexOf(lastLocal)
            val newer = if (index > 0) chapters.subList(0, index) else emptyList()
            newer.lastOrNull { !isRead(it.url) }?.let { return ContinueTarget(it.url, it.label, it) }
        }
        return chapters.lastOrNull { !isRead(it.url) }?.let { ContinueTarget(it.url, it.label, it) }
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
