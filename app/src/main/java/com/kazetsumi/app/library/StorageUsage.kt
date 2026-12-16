package com.kazetsumi.app.library

import java.io.File

/** Disk space used by downloaded chapters. */
object StorageUsage {
    /** Bytes of one chapter: its PDF or CBZ, or every file in its image folder. */
    fun bytes(chapter: LibraryChapter): Long =
        when {
            chapter.singleFilePath.isNotEmpty() -> File(chapter.singleFilePath).length()
            chapter.directory.isNotEmpty() ->
                File(chapter.directory)
                    .walkTopDown()
                    .filter { it.isFile }
                    .sumOf { it.length() }
            else -> 0L
        }

    fun bytes(chapters: List<LibraryChapter>): Long = chapters.sumOf(::bytes)
}
