package com.kazetsumi.app.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.roundToInt

/** Renders pages and thumbnails from a downloaded chapter PDF using Android's PdfRenderer. */
object PdfPages {
    private const val TAG = "PdfPages"
    private const val THUMBS_DIR = "pdf-thumbs"
    private const val EXPORTS_DIR = "exports"
    private const val THUMB_MAX_WIDTH = 360
    private const val READER_MAX_WIDTH = 1600
    private const val EXPORT_MAX_WIDTH = 1800
    private const val JPEG_QUALITY = 90
    private const val THUMB_QUALITY = 82
    private const val PAGE_DIGITS = 4

    /** Number of pages in [pdfPath], or 0 when the file is missing or unreadable. */
    fun pageCount(pdfPath: String): Int = withRenderer(pdfPath) { it.pageCount } ?: 0

    /** Renders zero-based [index] of [pdfPath] scaled to fit [maxWidth]. */
    suspend fun renderPage(
        pdfPath: String,
        index: Int,
        maxWidth: Int = READER_MAX_WIDTH,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            withRenderer(pdfPath) { renderer ->
                if (index !in 0 until renderer.pageCount) return@withRenderer null
                renderer.openPage(index).use { page -> render(page, maxWidth) }
            }
        }

    /** Cached JPEG thumbnail of page 0 of [pdfPath] for Library covers and chapter rows. */
    fun thumbnail(
        context: Context,
        pdfPath: String,
    ): File? {
        val pdfFile = File(pdfPath)
        if (!pdfFile.isFile) return null
        val cache = File(File(context.cacheDir, THUMBS_DIR), "${hash(pdfPath)}.jpg")
        if (cache.isFile && cache.lastModified() >= pdfFile.lastModified()) return cache
        val bitmap =
            withRenderer(pdfPath) { renderer ->
                if (renderer.pageCount <= 0) return@withRenderer null
                renderer.openPage(0).use { page -> render(page, THUMB_MAX_WIDTH) }
            } ?: return null
        return try {
            cache.parentFile?.mkdirs()
            cache.outputStream().buffered().use { bitmap.compress(Bitmap.CompressFormat.JPEG, THUMB_QUALITY, it) }
            cache
        } catch (e: IOException) {
            Log.w(TAG, "Could not write PDF thumbnail for $pdfPath", e)
            null
        } finally {
            bitmap.recycle()
        }
    }

    /** Renders every page of [pdfPath] to cached JPEG files (for Send to Kazeko and CBZ export). */
    suspend fun extractPages(
        context: Context,
        pdfPath: String,
    ): List<File> =
        withContext(Dispatchers.IO) {
            val pdfFile = File(pdfPath)
            if (!pdfFile.isFile) throw IOException("PDF file not found")
            val outDir = File(File(context.cacheDir, EXPORTS_DIR), "pdf-${hash(pdfPath)}")
            outDir.mkdirs()
            val files = mutableListOf<File>()
            val ok =
                withRenderer(pdfPath) { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        val target = File(outDir, "page-${(i + 1).toString().padStart(PAGE_DIGITS, '0')}.jpg")
                        if (!target.isFile || target.lastModified() < pdfFile.lastModified()) {
                            val bitmap = renderer.openPage(i).use { page -> render(page, EXPORT_MAX_WIDTH) }
                            try {
                                target.outputStream().buffered().use {
                                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
                                }
                            } finally {
                                bitmap.recycle()
                            }
                        }
                        files += target
                    }
                    true
                }
            if (ok != true || files.isEmpty()) throw IOException("Could not read PDF pages")
            files
        }

    private fun render(
        page: PdfRenderer.Page,
        maxWidth: Int,
    ): Bitmap {
        val scale = if (page.width > 0) (maxWidth.toFloat() / page.width).coerceAtMost(2f) else 1f
        val width = (page.width * scale).roundToInt().coerceAtLeast(1)
        val height = (page.height * scale).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    private inline fun <T> withRenderer(
        pdfPath: String,
        block: (PdfRenderer) -> T,
    ): T? {
        val file = File(pdfPath)
        if (!file.isFile) return null
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use(block)
            }
        } catch (e: IOException) {
            Log.w(TAG, "Could not open PDF $pdfPath", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "PDF is protected: $pdfPath", e)
            null
        }
    }

    private fun hash(text: String): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(text.toByteArray())
            .take(HASH_BYTES)
            .joinToString("") { "%02x".format(it) }

    private const val HASH_BYTES = 8
}
