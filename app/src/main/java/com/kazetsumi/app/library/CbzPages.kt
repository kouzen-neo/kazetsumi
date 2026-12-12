package com.kazetsumi.app.library

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** Reads thumbnails and pages from a downloaded chapter CBZ archive. */
object CbzPages {
    private const val TAG = "CbzPages"
    private const val THUMBS_DIR = "cbz-thumbs"
    private const val EXPORTS_DIR = "exports"
    private const val HASH_BYTES = 8
    private const val PAGE_DIGITS = 4
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "avif")

    /** Number of image entries in [cbzPath], or 0 when missing or unreadable. */
    fun pageCount(cbzPath: String): Int = withZip(cbzPath) { zip -> imageEntries(zip).size } ?: 0

    /** Cached first image of [cbzPath] for Library covers and chapter rows. */
    fun thumbnail(
        context: Context,
        cbzPath: String,
    ): File? {
        val cbzFile = File(cbzPath)
        if (!cbzFile.isFile) return null
        return withZip(cbzPath) { zip ->
            val first = imageEntries(zip).firstOrNull() ?: return@withZip null
            val ext = extensionOf(first.name)
            val target = File(File(context.cacheDir, THUMBS_DIR), "${hash(cbzPath)}.$ext")
            if (target.isFile && target.lastModified() >= cbzFile.lastModified()) return@withZip target
            target.parentFile?.mkdirs()
            zip.getInputStream(first).use { input ->
                target.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            target
        }
    }

    /** Extracts every image page of [cbzPath] into private cache for reading, PDF export, or sharing. */
    suspend fun extractPages(
        context: Context,
        cbzPath: String,
    ): List<File> =
        withContext(Dispatchers.IO) {
            val cbzFile = File(cbzPath)
            if (!cbzFile.isFile) throw IOException("CBZ file not found")
            val outDir = File(File(context.cacheDir, EXPORTS_DIR), "cbz-${hash(cbzPath)}")
            outDir.mkdirs()
            val files = mutableListOf<File>()
            val ok =
                withZip(cbzPath) { zip ->
                    imageEntries(zip).forEachIndexed { index, entry ->
                        val ext = extensionOf(entry.name)
                        val name = "page-${(index + 1).toString().padStart(PAGE_DIGITS, '0')}.$ext"
                        val target = File(outDir, name)
                        if (!target.isFile || target.lastModified() < cbzFile.lastModified()) {
                            zip.getInputStream(entry).use { input ->
                                target.outputStream().buffered().use { output -> input.copyTo(output) }
                            }
                        }
                        files += target
                    }
                    true
                }
            if (ok != true || files.isEmpty()) throw IOException("Could not read CBZ pages")
            files
        }

    private fun imageEntries(zip: ZipFile): List<ZipEntry> =
        zip
            .entries()
            .asSequence()
            .filter { !it.isDirectory && extensionOf(it.name) in IMAGE_EXTENSIONS }
            .sortedBy { it.name }
            .toList()

    private fun extensionOf(name: String): String = name.substringAfterLast('.', "").lowercase()

    private inline fun <T> withZip(
        cbzPath: String,
        block: (ZipFile) -> T,
    ): T? {
        val file = File(cbzPath)
        if (!file.isFile) return null
        return try {
            ZipFile(file).use(block)
        } catch (e: IOException) {
            Log.w(TAG, "Could not open CBZ $cbzPath", e)
            null
        }
    }

    private fun hash(text: String): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(text.toByteArray())
            .take(HASH_BYTES)
            .joinToString("") { "%02x".format(it) }
}
