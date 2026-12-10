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

/** Identifies a manga across downloads: [key] is "<site>:<url>". */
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
)

data class LibraryManga(
    val key: String = "",
    val title: String = "",
    val site: String = "",
    val url: String = "",
    val coverUrl: String? = null,
    val chapters: List<LibraryChapter> = emptyList(),
    val updatedAt: Long = 0,
)

private data class LibraryFile(
    val version: Int = LibraryStore.FORMAT_VERSION,
    val manga: List<LibraryManga> = emptyList(),
)

/**
 * The Library: manga with downloaded chapters, kept in files/library.json.
 * Small enough for a JSON file; written atomically through a temporary file.
 */
class LibraryStore(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val file = File(context.filesDir, FILE_NAME)
    private val gson = Gson()
    private val mutex = Mutex()
    private val _manga = MutableStateFlow(load())
    val manga: StateFlow<List<LibraryManga>> = _manga.asStateFlow()

    fun find(key: String): LibraryManga? = _manga.value.firstOrNull { it.key == key }

    suspend fun recordChapter(
        ref: MangaRef,
        chapter: LibraryChapter,
    ) = update { list ->
        val existing = list.firstOrNull { it.key == ref.key }
        val chapters = (existing?.chapters.orEmpty().filterNot { it.url == chapter.url } + chapter).sortedByDescending { it.downloadedAt }
        val entry =
            LibraryManga(
                key = ref.key,
                title = ref.title.ifEmpty { existing?.title.orEmpty() },
                site = ref.site,
                url = ref.url,
                coverUrl = ref.coverUrl ?: existing?.coverUrl,
                chapters = chapters,
                updatedAt = chapter.downloadedAt,
            )
        listOf(entry) + list.filterNot { it.key == ref.key }
    }

    /**
     * Removes the chapter from the Library but keeps its files, so the removal can be undone.
     * Returns the manga as it was before, or null if the chapter was not there.
     * Call [purge] with the chapter folder once the removal is final.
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
        update { list ->
            list.mapNotNull { manga ->
                if (manga.key != key || manga.chapters.none { it.url in chapterUrls }) return@mapNotNull manga
                before = manga
                val rest = manga.chapters.filterNot { it.url in chapterUrls }
                if (rest.isEmpty()) null else manga.copy(chapters = rest)
            }
        }
        return before
    }

    /** Removes the manga from the Library but keeps its files; see [removeChapter]. */
    suspend fun removeManga(key: String): LibraryManga? {
        var before: LibraryManga? = null
        update { list ->
            before = list.firstOrNull { it.key == key }
            list.filterNot { it.key == key }
        }
        return before
    }

    /** Puts back a manga returned by [removeManga] or [removeChapter], keeping newer chapters. */
    suspend fun restore(manga: LibraryManga) =
        update { list ->
            val current = list.firstOrNull { it.key == manga.key }
            val chapters =
                (current?.chapters.orEmpty() + manga.chapters.filter { old -> current?.chapters.orEmpty().none { it.url == old.url } })
                    .sortedByDescending { it.downloadedAt }
            val merged = (current ?: manga).copy(chapters = chapters, updatedAt = maxOf(manga.updatedAt, current?.updatedAt ?: 0))
            (listOf(merged) + list.filterNot { it.key == manga.key }).sortedByDescending { it.updatedAt }
        }

    /** Deletes chapter folders that no Library entry uses any more (one may have been downloaded again). */
    suspend fun purge(directories: List<String>) =
        mutex.withLock {
            val inUse = _manga.value.flatMap { manga -> manga.chapters.map { it.directory } }.toSet()
            withContext(Dispatchers.IO) {
                directories.filterNot { it in inUse }.forEach { dir ->
                    val files =
                        File(dir)
                            .walkTopDown()
                            .filter { it.isFile }
                            .map { it.path }
                            .toList()
                    if (!File(dir).deleteRecursively()) Log.w(TAG, "Could not delete $dir completely")
                    // Scanning the deleted paths drops them from file pickers and galleries.
                    MediaIndex.scan(appContext, files)
                }
            }
        }

    private suspend fun update(change: (List<LibraryManga>) -> List<LibraryManga>) =
        mutex.withLock {
            // Changes may delete chapter folders, so they run on the IO dispatcher too.
            val next = withContext(Dispatchers.IO) { change(_manga.value).also { save(it) } }
            _manga.value = next
        }

    private fun load(): List<LibraryManga> {
        if (!file.exists()) return emptyList()
        return try {
            gson.fromJson(file.readText(), LibraryFile::class.java)?.manga.orEmpty()
        } catch (e: JsonParseException) {
            Log.e(TAG, "Library file is damaged; keeping a copy and starting empty", e)
            file.copyTo(File(file.path + ".damaged"), overwrite = true)
            emptyList()
        } catch (e: IOException) {
            Log.e(TAG, "Could not read the library", e)
            emptyList()
        }
    }

    private fun save(list: List<LibraryManga>) {
        val temp = File(file.path + ".tmp")
        temp.writeText(gson.toJson(LibraryFile(manga = list)))
        if (!temp.renameTo(file)) throw IOException("Could not save the library")
    }

    companion object {
        const val FORMAT_VERSION = 1
        private const val TAG = "LibraryStore"
        private const val FILE_NAME = "library.json"
    }
}
