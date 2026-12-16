package com.kazetsumi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LibraryBackupTest {
    private fun chapter(
        url: String,
        at: Long,
    ) = LibraryChapter(url = url, label = url, directory = "/storage/$url", pages = 3, downloadedAt = at)

    @Test
    fun encodeAndDecodeKeepLibraryAndSettings() {
        val backup =
            BackupFile(
                format = LibraryBackup.FORMAT,
                version = LibraryBackup.VERSION,
                manga = listOf(LibraryManga(key = "a:1", title = "A", bookmarked = true, readChapters = setOf("c1"))),
                readUrls = setOf("c1"),
                settings = mapOf("use_doh" to false, "reader_mode" to "PAGED_RTL"),
            )
        val decoded = LibraryBackup.decode(LibraryBackup.encode(backup))
        assertEquals("A", decoded.manga.single().title)
        assertTrue(decoded.manga.single().bookmarked)
        assertEquals(setOf("c1"), decoded.readUrls)
        assertEquals(false, decoded.settings["use_doh"])
        assertEquals("PAGED_RTL", decoded.settings["reader_mode"])
    }

    @Test(expected = IOException::class)
    fun decodeRejectsOtherJson() {
        LibraryBackup.decode("""{"version": 1, "manga": []}""")
    }

    @Test(expected = IOException::class)
    fun decodeRejectsNewerVersions() {
        LibraryBackup.decode("""{"format": "${LibraryBackup.FORMAT}", "version": ${LibraryBackup.VERSION + 1}}""")
    }

    @Test
    fun mergeKeepsCurrentEntriesAndSkipsMissingFiles() {
        val current = listOf(LibraryManga(key = "a:1", title = "A", chapters = listOf(chapter("c2", 2)), readChapters = setOf("c2")))
        val backup =
            listOf(
                LibraryManga(
                    key = "a:1",
                    title = "A",
                    chapters = listOf(chapter("c1", 1), chapter("gone", 3)),
                    bookmarked = true,
                    readChapters = setOf("c1"),
                    category = LibraryStore.CATEGORY_READING,
                ),
                LibraryManga(key = "b:1", title = "B", bookmarked = true),
                LibraryManga(key = "c:1", title = "C", chapters = listOf(chapter("gone2", 1))),
            )
        val (merged, read, result) =
            LibraryBackup.merge(current, setOf("c2"), backup, setOf("c1")) { !it.url.startsWith("gone") }

        val a = merged.first { it.key == "a:1" }
        assertEquals(listOf("c2", "c1"), a.chapters.map { it.url })
        assertTrue(a.bookmarked)
        assertEquals(setOf("c1", "c2"), a.readChapters)
        assertEquals(LibraryStore.CATEGORY_READING, a.category)
        assertTrue(merged.any { it.key == "b:1" })
        // A manga with no files left and no bookmark is not restored.
        assertFalse(merged.any { it.key == "c:1" })
        assertEquals(setOf("c1", "c2"), read)
        assertEquals(RestoreResult(manga = 1, chapters = 1), result)
    }
}
