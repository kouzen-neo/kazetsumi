package com.kazetsumi.app.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DownloadPathsTest {
    @Test
    fun pdfTargetSanitizesAndShortensLongNames() {
        val root = File("/tmp/kazetsumi")
        val longTitle = "Tensei Shita: " + "A".repeat(150) + " / ?"
        val file = DownloadPaths.pdfTarget(root, "rawkuma", longTitle, "Chapter 12.5: Rain / Storm")
        assertEquals("rawkuma", file.parentFile?.parentFile?.name)
        assertTrue(file.parentFile!!.name.length <= 80)
        assertEquals("Chapter 12.5_ Rain _ Storm.pdf", file.name)
    }

    @Test
    fun cbzTargetUsesCbzExtension() {
        val root = File("/tmp/kazetsumi")
        val file = DownloadPaths.cbzTarget(root, "mangadex", "Sample Title", "Chapter 5")
        assertEquals("mangadex", file.parentFile?.parentFile?.name)
        assertEquals("Sample Title", file.parentFile?.name)
        assertEquals("Chapter 5.cbz", file.name)
    }

    @Test
    fun titlesInOtherScriptsGetTheirOwnFolders() {
        val root = File("/tmp/kazetsumi")
        val first = DownloadPaths.cbzTarget(root, "rawkuma", "葬送のフリーレン", "Chapter 1")
        val second = DownloadPaths.cbzTarget(root, "rawkuma", "薬屋のひとりごと", "Chapter 1")
        assertEquals("葬送のフリーレン", first.parentFile?.name)
        assertEquals("薬屋のひとりごと", second.parentFile?.name)
    }

    @Test
    fun targetOfAnotherChapterIsNotReused() {
        val root = File("/tmp/kazetsumi")
        val first = DownloadPaths.pdfTarget(root, "mangadex", "Sample Title", "Chapter 5")
        val second = DownloadPaths.pdfTarget(root, "mangadex", "Sample Title", "Chapter 5") { it == first.path }
        assertEquals("Chapter 5 (2).pdf", second.name)
        assertEquals(first.parentFile, second.parentFile)
    }
}
