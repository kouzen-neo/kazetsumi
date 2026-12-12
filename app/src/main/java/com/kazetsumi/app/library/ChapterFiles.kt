package com.kazetsumi.app.library

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Image files of a downloaded chapter, and CBZ export. */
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
            ZipOutputStream(target.outputStream().buffered()).use { zip ->
                zip.setLevel(java.util.zip.Deflater.NO_COMPRESSION)
                for (page in pageFiles) {
                    zip.putNextEntry(ZipEntry(page.name))
                    page.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            target
        }

    /**
     * Writes the pages as a PDF, one image per page at its own size. Large pages are scaled
     * down by powers of two so a long strip stays within PDF and memory limits.
     */
    suspend fun exportPdf(
        directory: String,
        target: File,
    ): File =
        withContext(Dispatchers.IO) {
            target.parentFile?.mkdirs()
            val pdf = PdfDocument()
            try {
                var written = 0
                for (page in pages(directory)) {
                    val bitmap = decodeForPdf(page)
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
                if (written == 0) throw IOException("No readable pages in $directory")
                target.outputStream().buffered().use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }
            target
        }

    private fun decodeForPdf(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > PDF_MAX_WIDTH || bounds.outHeight / sample > PDF_MAX_HEIGHT) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Wide enough for print-size scans; PDF pages may be at most 14,400 units on a side. */
    private const val PDF_MAX_WIDTH = 2000
    private const val PDF_MAX_HEIGHT = 14_400
    private const val TAG = "ChapterFiles"
}
