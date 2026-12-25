package com.kazetsumi.app.library

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.util.Log
import com.kazetsumi.app.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Maximum page width used when packing images into a PDF. */
enum class PdfQuality(
    val settingValue: String,
    val maxWidth: Int,
) {
    ORIGINAL(Settings.PDF_ORIGINAL, 2000),
    BALANCED(Settings.PDF_BALANCED, 1400),
    COMPACT(Settings.PDF_COMPACT, 1000),
    ;

    companion object {
        fun fromSetting(value: String): PdfQuality = entries.firstOrNull { it.settingValue == value } ?: BALANCED
    }
}

/** Image files of a downloaded chapter, and CBZ/PDF export. */
object ChapterFiles {
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "avif")

    fun pages(directory: String): List<File> =
        File(directory)
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
            .sortedBy { it.name }

    /** Writes the chapter as a CBZ (a zip of its pages, stored without recompression). */
    suspend fun exportCbz(
        directory: String,
        target: File,
    ): File = exportCbzFromFiles(pages(directory), target)

    /** Writes [pageFiles] into a CBZ archive without recompression. */
    suspend fun exportCbzFromFiles(
        pageFiles: List<File>,
        target: File,
    ): File =
        withContext(Dispatchers.IO) {
            if (pageFiles.isEmpty()) throw IOException("No pages to export")
            target.parentFile?.mkdirs()
            val entryNames = entryNames(pageFiles.map { it.name })
            ZipOutputStream(target.outputStream().buffered()).use { zip ->
                zip.setLevel(java.util.zip.Deflater.NO_COMPRESSION)
                pageFiles.zip(entryNames).forEach { (page, entryName) ->
                    zip.putNextEntry(ZipEntry(entryName))
                    page.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            target
        }

    /**
     * Archive names for [pageNames]. CBZ readers sort pages by name, so when the names repeat or
     * are not in order (chapters merged into a volume) every page gets a running number in front.
     */
    internal fun entryNames(pageNames: List<String>): List<String> {
        if (pageNames.zipWithNext().all { (a, b) -> a < b }) return pageNames
        val digits = maxOf(ENTRY_DIGITS, pageNames.size.toString().length)
        return pageNames.mapIndexed { index, name -> "${(index + 1).toString().padStart(digits, '0')}_$name" }
    }

    /**
     * Writes the pages as a PDF, one image per page at its own size. Large pages are scaled
     * down by powers of two so a long strip stays within PDF and memory limits.
     */
    suspend fun exportPdf(
        directory: String,
        target: File,
        quality: PdfQuality = PdfQuality.BALANCED,
    ): File = exportPdfFromFiles(pages(directory), target, quality)

    /** Writes [pageFiles] into a single PDF document using [quality] width bounds. */
    suspend fun exportPdfFromFiles(
        pageFiles: List<File>,
        target: File,
        quality: PdfQuality = PdfQuality.BALANCED,
    ): File =
        withContext(Dispatchers.IO) {
            if (pageFiles.isEmpty()) throw IOException("No readable pages to export")
            target.parentFile?.mkdirs()
            val pdf = PdfDocument()
            try {
                var written = 0
                for (page in pageFiles) {
                    val bitmap = decodeForPdf(page, quality.maxWidth)
                    if (bitmap == null) {
                        Log.w(TAG, "Skipped unreadable page ${page.name}")
                        continue
                    }
                    val info = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, written + 1).create()
                    val pdfPage = pdf.startPage(info)
                    pdfPage.canvas.drawBitmap(bitmap, 0f, 0f, null)
                    pdf.finishPage(pdfPage)
                    bitmap.recycle()
                    written++
                }
                if (written == 0) throw IOException("No readable pages to export")
                target.outputStream().buffered().use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }
            target
        }

    private fun decodeForPdf(
        file: File,
        maxWidth: Int,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxWidth || bounds.outHeight / sample > PDF_MAX_HEIGHT) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** PDF pages may be at most 14,400 units on a side. */
    private const val PDF_MAX_HEIGHT = 14_400
    private const val ENTRY_DIGITS = 4
    private const val TAG = "ChapterFiles"
}
