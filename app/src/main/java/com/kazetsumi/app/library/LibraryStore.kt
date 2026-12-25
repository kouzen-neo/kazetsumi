package com.kazetsumi.app.library

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.kazetsumi.app.download.MediaIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Identifies a manga across downloads and bookmarks: [key] is "<site>:<url>". */
data class MangaRef(
    val key: String,
    val title: String,
    val site: String,
    val url: String,
    val coverUrl: String?,
) {
    companion object {
        fun keyFor(
            site: String,
            url: String,
        ) = "$site:$url"
    }
}

data class LibraryChapter(
    val url: String = "",
    val label: String = "",
    val directory: String = "",
    val pages: Int = 0,
    val downloadedAt: Long = 0,
    /** Non-empty when the chapter was downloaded directly as a single PDF file. */
    val pdfPath: String = "",
    /** Non-empty when the chapter was downloaded directly as a single CBZ file. */
    val cbzPath: String = "",
    /** ISO language code when known (for example "ja", "en", "ko", "zh"). */
    val language: String = "",
) {
    val isPdf get() = pdfPath.isNotEmpty()
    val isCbz get() = cbzPath.isNotEmpty()
    val singleFilePath get() = pdfPath.ifEmpty { cbzPath }
}

data class LibraryManga(
    val key: String = "",
    val title: String = "",
    val site: String = "",
    val url: String = "",
    val coverUrl: String? = null,
    val chapters: List<LibraryChapter> = emptyList(),
    val updatedAt: Long = 0,
    val bookmarked: Boolean = false,
    /** Source-specific manga id when added from Browse, so Library can open the native detail screen. */
    val sourceId: String = "",
    val readChapters: Set<String> = emptySet(),
    val lastReadChapterUrl: String = "",
    val lastReadPage: Int = 0,
    /** Optional user category: "", "READING", "TO_TRANSLATE", or "COMPLETED". */
    val category: String = "",
    /** Chapters discovered since the user last checked this manga. */
    val newChaptersCount: Int = 0,
    /** Chapter URLs already seen during previous update checks. */
    val knownChapterUrls: Set<String> = emptySet(),
    /** Reading mode chosen for this manga ("" uses the language default or the global setting). */
    val readerMode: String = "",
)

private data class LibraryFile(
    val version: Int = LibraryStore.FORMAT_VERSION,
    val manga: List<LibraryManga> = emptyList(),
    val readUrls: Set<String> = emptySet(),
)

/**
 * The Library: downloaded and bookmarked manga plus read history, kept in files/library.json.
 * Small enough for a JSON file; written atomically through a temporary file.
 */
class LibraryStore(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val file = File(context.filesDir, FILE_NAME)
    private val gson = Gson()
    private val mutex = Mutex()
    private val initial = load()
    private val _manga = MutableStateFlow(initial.manga)
    val manga: StateFlow<List<LibraryManga>> = _manga.asStateFlow()
    private val _readUrls = MutableStateFlow(initial.readUrls)
    val readUrls: StateFlow<Set<String>> = _readUrls.asStateFlow()

    fun find(key: String): LibraryManga? = _manga.value.firstOrNull { it.key == key }

    fun findChapter(chapterUrl: String): LibraryChapter? =
        _manga.value.firstNotNullOfOrNull { manga -> manga.chapters.firstOrNull { it.url == chapterUrl } }

    fun lastReadPageFor(
        mangaKey: String,
        chapterUrl: String,
    ): Int {
        val entry = find(mangaKey) ?: return 0
        return if (entry.lastReadChapterUrl == chapterUrl) entry.lastReadPage else 0
    }

    suspend fun recordChapter(
        ref: MangaRef,
        chapter: LibraryChapter,
        sourceId: String = "",
    ) = update { list, read ->
        val existing = list.firstOrNull { it.key == ref.key }
        val chapters = ChapterOrder.newestFirst(existing?.chapters.orEmpty().filterNot { it.url == chapter.url } + chapter)
        val entry =
            LibraryManga(
                key = ref.key,
                title = ref.title.ifEmpty { existing?.title.orEmpty() },
                site = ref.site,
                url = ref.url,
                coverUrl = keptCover(existing?.coverUrl) ?: ref.coverUrl ?: existing?.coverUrl,
                chapters = chapters,
                updatedAt = chapter.downloadedAt,
                bookmarked = existing?.bookmarked ?: false,
                sourceId = sourceId.ifEmpty { existing?.sourceId.orEmpty() },
                readChapters = existing?.readChapters.orEmpty(),
                lastReadChapterUrl = existing?.lastReadChapterUrl.orEmpty(),
                lastReadPage = existing?.lastReadPage ?: 0,
                category = existing?.category.orEmpty(),
                readerMode = existing?.readerMode.orEmpty(),
                newChaptersCount = existing?.newChaptersCount ?: 0,
                knownChapterUrls = existing?.knownChapterUrls.orEmpty() + chapter.url,
            )
        (listOf(entry) + list.filterNot { it.key == ref.key }) to read
    }

    /** Toggles bookmark status for [ref] and returns the new bookmarked state. */
    suspend fun toggleBookmark(
        ref: MangaRef,
        sourceId: String = "",
    ): Boolean {
        var nowBookmarked = false
        val now = System.currentTimeMillis()
        update { list, read ->
            val existing = list.firstOrNull { it.key == ref.key }
            val next =
                if (existing == null) {
                    nowBookmarked = true
                    listOf(
                        LibraryManga(
                            key = ref.key,
                            title = ref.title,
                            site = ref.site,
                            url = ref.url,
                            coverUrl = ref.coverUrl,
                            updatedAt = now,
                            bookmarked = true,
                            sourceId = sourceId,
                        ),
                    ) + list
                } else {
                    nowBookmarked = !existing.bookmarked
                    if (!nowBookmarked && existing.chapters.isEmpty()) {
                        list.filterNot { it.key == ref.key }
                    } else {
                        val updated =
                            existing.copy(
                                title = ref.title.ifEmpty { existing.title },
                                coverUrl = keptCover(existing.coverUrl) ?: ref.coverUrl ?: existing.coverUrl,
                                sourceId = sourceId.ifEmpty { existing.sourceId },
                                bookmarked = nowBookmarked,
                                updatedAt = if (nowBookmarked) now else existing.updatedAt,
                            )
                        list.map { if (it.key == ref.key) updated else it }
                    }
                }
            next to read
        }
        return nowBookmarked
    }

    /** Assigns a category tag ("", "READING", "TO_TRANSLATE", "COMPLETED") to a Library entry. */
    suspend fun setCategory(
        key: String,
        category: String,
    ) = update { list, read ->
        list.map { if (it.key == key) it.copy(category = category) else it } to read
    }

    /** Replaces the cover shown for a Library entry. */
    suspend fun setCover(
        key: String,
        coverUrl: String,
    ) = update { list, read ->
        list.map { if (it.key == key) it.copy(coverUrl = coverUrl) else it } to read
    }

    /** Takes [category] off every manga that has it (used when a custom category is removed). */
    suspend fun clearCategory(category: String) =
        update { list, read ->
            list.map { if (it.category == category) it.copy(category = CATEGORY_NONE) else it } to read
        }

    /** Remembers the reading mode for one manga. */
    suspend fun setReaderMode(
        key: String,
        mode: String,
    ) = update { list, read ->
        list.map { if (it.key == key) it.copy(readerMode = mode) else it } to read
    }

    /** Saves the current page position for resume-reading without marking the chapter finished yet. */
    suspend fun saveReadPage(
        chapterUrl: String,
        mangaKey: String,
        page: Int,
    ) {
        if (chapterUrl.isEmpty() || mangaKey.isEmpty()) return
        update { list, read ->
            val nextList =
                list.map { manga ->
                    if (manga.key != mangaKey) {
                        manga
                    } else {
                        manga.copy(lastReadChapterUrl = chapterUrl, lastReadPage = page.coerceAtLeast(0))
                    }
                }
            nextList to read
        }
    }

    /** Records a chapter as read and updates the manga's last-read position when in Library. */
    suspend fun markChapterRead(
        chapterUrl: String,
        mangaKey: String = "",
        page: Int = 0,
    ) {
        if (chapterUrl.isEmpty()) return
        update { list, read ->
            val nextRead = read + chapterUrl
            val nextList =
                list.map { manga ->
                    val matches = manga.key == mangaKey || manga.chapters.any { it.url == chapterUrl }
                    if (!matches) {
                        manga
                    } else {
                        manga.copy(
                            readChapters = manga.readChapters + chapterUrl,
                            lastReadChapterUrl = chapterUrl,
                            lastReadPage = page.coerceAtLeast(0),
                        )
                    }
                }
            nextList to nextRead
        }
    }

    /** Marks several chapters as read without moving the last-read position. */
    suspend fun markChaptersRead(
        mangaKey: String,
        chapterUrls: Collection<String>,
    ) {
        if (chapterUrls.isEmpty()) return
        update { list, read ->
            val nextList = list.map { if (it.key == mangaKey) it.copy(readChapters = it.readChapters + chapterUrls) else it }
            nextList to read + chapterUrls
        }
    }

    /** Flips a chapter between read and unread. */
    suspend fun toggleChapterRead(
        chapterUrl: String,
        mangaKey: String = "",
    ): Boolean {
        if (chapterUrl.isEmpty()) return false
        var nowRead = false
        update { list, read ->
            val already = chapterUrl in read || list.any { it.key == mangaKey && chapterUrl in it.readChapters }
            nowRead = !already
            val nextRead = if (nowRead) read + chapterUrl else read - chapterUrl
            val nextList =
                list.map { manga ->
                    val matches = manga.key == mangaKey || manga.chapters.any { it.url == chapterUrl }
                    if (!matches) {
                        manga
                    } else {
                        val updatedSet = if (nowRead) manga.readChapters + chapterUrl else manga.readChapters - chapterUrl
                        manga.copy(readChapters = updatedSet)
                    }
                }
            nextList to nextRead
        }
        return nowRead
    }

    /**
     * Compares [latestChapterUrls] against what was previously known for [key].
     * The first check seeds the baseline without inflating the badge; subsequent checks count new chapters.
     * Returns the URLs found new by this check.
     */
    suspend fun recordChapterScan(
        key: String,
        latestChapterUrls: Set<String>,
    ): Set<String> {
        var added = emptySet<String>()
        update { list, read ->
            val next =
                list.map { manga ->
                    if (manga.key != key) return@map manga
                    val baseline = manga.knownChapterUrls + manga.chapters.map { it.url } + manga.readChapters
                    if (baseline.isEmpty()) {
                        manga.copy(knownChapterUrls = latestChapterUrls)
                    } else {
                        val fresh = latestChapterUrls - baseline
                        added = fresh
                        manga.copy(
                            knownChapterUrls = baseline + latestChapterUrls,
                            newChaptersCount = manga.newChaptersCount + fresh.size,
                            updatedAt = if (fresh.isNotEmpty()) System.currentTimeMillis() else manga.updatedAt,
                        )
                    }
                }
            next to read
        }
        return added
    }

    /** Clears the "new chapters" badge once the user opens the manga's chapter list. */
    suspend fun clearNewChapters(key: String) =
        update { list, read ->
            list.map { if (it.key == key && it.newChaptersCount > 0) it.copy(newChaptersCount = 0) else it } to read
        }

    /**
     * Removes the chapter from the Library but keeps its files, so the removal can be undone.
     * Returns the manga as it was before, or null if the chapter was not there.
     * Call [purgeChapters] once the removal is final.
     */
    suspend fun removeChapter(
        key: String,
        chapterUrl: String,
    ): LibraryManga? = removeChapters(key, setOf(chapterUrl))

    /** Removes several chapters at once; returns the manga as it was, for [restore]. */
    suspend fun removeChapters(
        key: String,
        chapterUrls: Set<String>,
    ): LibraryManga? {
        var before: LibraryManga? = null
        update { list, read ->
            val next =
                list.mapNotNull { manga ->
                    if (manga.key != key || manga.chapters.none { it.url in chapterUrls }) return@mapNotNull manga
                    before = manga
                    val rest = manga.chapters.filterNot { it.url in chapterUrls }
                    if (rest.isEmpty() && !manga.bookmarked) null else manga.copy(chapters = rest)
                }
            next to read
        }
        return before
    }

    /** Removes the manga from the Library but keeps its files; see [removeChapter]. */
    suspend fun removeManga(key: String): LibraryManga? {
        var before: LibraryManga? = null
        update { list, read ->
            before = list.firstOrNull { it.key == key }
            list.filterNot { it.key == key } to read
        }
        return before
    }

    /** Puts back a manga returned by [removeManga] or [removeChapter], keeping newer chapters. */
    suspend fun restore(manga: LibraryManga) =
        update { list, read ->
            val current = list.firstOrNull { it.key == manga.key }
            val chapters =
                ChapterOrder.newestFirst(
                    current?.chapters.orEmpty() + manga.chapters.filter { old -> current?.chapters.orEmpty().none { it.url == old.url } },
                )
            val merged =
                (current ?: manga).copy(
                    chapters = chapters,
                    bookmarked = manga.bookmarked || (current?.bookmarked == true),
                    updatedAt = maxOf(manga.updatedAt, current?.updatedAt ?: 0),
                )
            (listOf(merged) + list.filterNot { it.key == manga.key }).sortedByDescending { it.updatedAt } to read
        }

    /** Merges a backup into the Library; see [LibraryBackup.merge]. */
    suspend fun restoreBackup(backup: BackupFile): RestoreResult {
        var result = RestoreResult(0, 0)
        update { list, read ->
            val (manga, readUrls, counts) = LibraryBackup.merge(list, read, backup.manga, backup.readUrls, LibraryBackup::filesExist)
            result = counts
            manga to readUrls
        }
        return result
    }

    /** Deletes files of removed chapters (image folders, PDFs, or CBZs) that no Library entry uses any more. */
    suspend fun purgeChapters(chapters: List<LibraryChapter>) =
        mutex.withLock {
            val activeChapters = _manga.value.flatMap { it.chapters }
            val dirsInUse = activeChapters.filter { it.singleFilePath.isEmpty() }.map { it.directory }.toSet()
            val filesInUse = activeChapters.mapNotNull { it.singleFilePath.takeIf(String::isNotEmpty) }.toSet()
            withContext(Dispatchers.IO) {
                chapters.forEach { chapter ->
                    val singlePath = chapter.singleFilePath
                    if (singlePath.isNotEmpty()) {
                        if (singlePath !in filesInUse) {
                            val singleFile = File(singlePath)
                            if (singleFile.exists() && !singleFile.delete()) {
                                Log.w(TAG, "Could not delete $singlePath")
                            }
                            MediaIndex.scan(appContext, listOf(singlePath))
                            val parent = singleFile.parentFile
                            if (parent != null && parent.isDirectory && parent.listFiles().isNullOrEmpty()) {
                                parent.delete()
                            }
                        }
                    } else if (chapter.directory.isNotEmpty() && chapter.directory !in dirsInUse) {
                        val dir = File(chapter.directory)
                        val files =
                            dir
                                .walkTopDown()
                                .filter { it.isFile }
                                .map { it.path }
                                .toList()
                        if (dir.exists() && !dir.deleteRecursively()) {
                            Log.w(TAG, "Could not delete ${chapter.directory} completely")
                        }
                        MediaIndex.scan(appContext, files)
                    }
                }
            }
        }

    private suspend fun update(change: (List<LibraryManga>, Set<String>) -> Pair<List<LibraryManga>, Set<String>>) =
        mutex.withLock {
            val (nextManga, nextRead) =
                withContext(Dispatchers.IO) {
                    change(_manga.value, _readUrls.value).also { (m, r) -> save(m, r) }
                }
            _manga.value = nextManga
            _readUrls.value = nextRead
        }

    private fun load(): LibraryFile {
        if (!file.exists()) return LibraryFile()
        return try {
            val parsed = gson.fromJson(file.readText(), LibraryFile::class.java) ?: LibraryFile()
            val mergedRead = parsed.readUrls + parsed.manga.flatMap { it.readChapters }
            // Older versions saved chapters in download order.
            val ordered = parsed.manga.map { it.copy(chapters = ChapterOrder.newestFirst(it.chapters)) }
            parsed.copy(manga = ordered, readUrls = mergedRead)
        } catch (e: JsonParseException) {
            Log.e(TAG, "Library file is damaged; keeping a copy and starting empty", e)
            file.copyTo(File(file.path + ".damaged"), overwrite = true)
            LibraryFile()
        } catch (e: IOException) {
            Log.e(TAG, "Could not read the library", e)
            LibraryFile()
        }
    }

    private fun save(
        list: List<LibraryManga>,
        readUrls: Set<String>,
    ) {
        val temp = File(file.path + ".tmp")
        temp.writeText(gson.toJson(LibraryFile(manga = list, readUrls = readUrls)))
        if (!temp.renameTo(file)) throw IOException("Could not save the library")
    }

    /** A cover the user picked from a page (a local file) is kept over the source's cover. */
    private fun keptCover(current: String?): String? = current?.takeIf { it.startsWith(FILE_COVER_PREFIX) }

    companion object {
        private const val FILE_COVER_PREFIX = "file:"
        const val FORMAT_VERSION = 1
        const val CATEGORY_NONE = ""
        const val CATEGORY_READING = "READING"
        const val CATEGORY_TO_TRANSLATE = "TO_TRANSLATE"
        const val CATEGORY_COMPLETED = "COMPLETED"
        val CATEGORIES = listOf(CATEGORY_NONE, CATEGORY_READING, CATEGORY_TO_TRANSLATE, CATEGORY_COMPLETED)
        private const val TAG = "LibraryStore"
        private const val FILE_NAME = "library.json"
    }
}
