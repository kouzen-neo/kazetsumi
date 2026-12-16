package com.kazetsumi.app.library

import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What a backup file holds: the Library, read history, and user settings. */
data class BackupFile(
    val format: String = "",
    val version: Int = 0,
    val createdAt: Long = 0,
    val appVersion: String = "",
    val manga: List<LibraryManga> = emptyList(),
    val readUrls: Set<String> = emptySet(),
    val settings: Map<String, Any?> = emptyMap(),
)

/** Counts shown after a restore. */
data class RestoreResult(
    val manga: Int,
    val chapters: Int,
)

/** Writes and reads backup JSON and merges a backup into the current Library. */
object LibraryBackup {
    const val FORMAT = "kazetsumi-backup"
    const val VERSION = 1
    const val MIME_TYPE = "application/json"

    private val gson = Gson()

    /** Suggested file name, for example "kazetsumi-backup-2026-12-16.json". */
    fun fileName(now: Long): String = "kazetsumi-backup-${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))}.json"

    fun encode(backup: BackupFile): String = gson.toJson(backup)

    /** Parses [json]; throws [IOException] when it is not a Kazetsumi backup this version can read. */
    fun decode(json: String): BackupFile {
        val backup =
            try {
                gson.fromJson(json, BackupFile::class.java)
            } catch (e: JsonParseException) {
                throw IOException("The file is not a Kazetsumi backup", e)
            } ?: throw IOException("The file is empty")
        if (backup.format != FORMAT) throw IOException("The file is not a Kazetsumi backup")
        if (backup.version > VERSION) throw IOException("The backup was made by a newer Kazetsumi; update the app first")
        return backup
    }

    /** True when the chapter's files are on this device (backups can come from another phone). */
    fun filesExist(chapter: LibraryChapter): Boolean =
        when {
            chapter.singleFilePath.isNotEmpty() -> File(chapter.singleFilePath).isFile
            chapter.directory.isNotEmpty() -> File(chapter.directory).isDirectory
            else -> false
        }

    /**
     * Merges [backup] into [current]: nothing in the current Library is lost, read history is
     * joined, and backed-up chapters are kept only when [exists] finds their files.
     */
    fun merge(
        current: List<LibraryManga>,
        currentRead: Set<String>,
        backup: List<LibraryManga>,
        backupRead: Set<String>,
        exists: (LibraryChapter) -> Boolean,
    ): Triple<List<LibraryManga>, Set<String>, RestoreResult> {
        var addedManga = 0
        var addedChapters = 0
        val byKey = current.associateBy { it.key }.toMutableMap()
        for (saved in backup) {
            if (saved.key.isEmpty()) continue
            val present = byKey[saved.key]
            val known =
                present
                    ?.chapters
                    .orEmpty()
                    .map { it.url }
                    .toSet()
            val restoredChapters = saved.chapters.filter { it.url !in known && exists(it) }
            addedChapters += restoredChapters.size
            if (present == null) {
                if (restoredChapters.isEmpty() && !saved.bookmarked) continue
                addedManga++
                byKey[saved.key] = saved.copy(chapters = restoredChapters.sortedByDescending { it.downloadedAt })
            } else {
                byKey[saved.key] =
                    present.copy(
                        chapters = (present.chapters + restoredChapters).sortedByDescending { it.downloadedAt },
                        bookmarked = present.bookmarked || saved.bookmarked,
                        coverUrl = present.coverUrl ?: saved.coverUrl,
                        sourceId = present.sourceId.ifEmpty { saved.sourceId },
                        readChapters = present.readChapters + saved.readChapters,
                        category = present.category.ifEmpty { saved.category },
                        readerMode = present.readerMode.ifEmpty { saved.readerMode },
                        lastReadChapterUrl = present.lastReadChapterUrl.ifEmpty { saved.lastReadChapterUrl },
                        lastReadPage = if (present.lastReadChapterUrl.isEmpty()) saved.lastReadPage else present.lastReadPage,
                        knownChapterUrls = present.knownChapterUrls + saved.knownChapterUrls,
                        updatedAt = maxOf(present.updatedAt, saved.updatedAt),
                    )
            }
        }
        val merged = byKey.values.sortedByDescending { it.updatedAt }
        return Triple(merged, currentRead + backupRead, RestoreResult(addedManga, addedChapters))
    }
}
