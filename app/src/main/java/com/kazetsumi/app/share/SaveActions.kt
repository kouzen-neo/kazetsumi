package com.kazetsumi.app.share

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.FileNames
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.PdfQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** File types a chapter can be saved as. */
enum class ExportFormat(
    val extension: String,
    val mime: String,
) {
    PDF("pdf", "application/pdf"),
    CBZ("cbz", "application/x-cbz"),
}

/**
 * Saves downloaded chapters as PDF or CBZ files to a place the user picked in the system file
 * manager. Every function throws [IOException] when a file cannot be written; an unfinished file
 * is deleted, but a file the user chose to replace is kept when nothing was written to it yet.
 */
object SaveActions {
    private const val TAG = "SaveActions"
    private const val EXPORT_DIR = "exports"

    /** Suggested file name for one chapter. */
    fun chapterFileName(
        seriesTitle: String,
        chapter: LibraryChapter,
        format: ExportFormat,
    ): String = "${FileNames.titled(seriesTitle, chapter.label)}.${format.extension}"

    /** Suggested file name for [count] chapters in one file. */
    fun volumeFileName(
        seriesTitle: String,
        count: Int,
        format: ExportFormat,
    ): String = "${FileNames.titled(seriesTitle, "$count chapters")}.${format.extension}"

    /** Writes one file with the pages of [chapters], in the order given, and returns its name. */
    suspend fun saveFile(
        context: Context,
        chapters: List<LibraryChapter>,
        format: ExportFormat,
        quality: PdfQuality,
        target: Uri,
    ): String {
        writeDocument(context, chapters, format, quality, target)
        return withContext(Dispatchers.IO) { displayName(context, target) }
    }

    /** Writes one file per chapter into the picked [folder]. */
    suspend fun saveToFolder(
        context: Context,
        chapters: List<LibraryChapter>,
        seriesTitle: String,
        format: ExportFormat,
        quality: PdfQuality,
        folder: Uri,
    ) {
        val names = FileNames.exportNames(seriesTitle, chapters.map { it.label })
        chapters.zip(names).forEach { (chapter, name) ->
            val target = withContext(Dispatchers.IO) { createDocument(context, folder, "$name.${format.extension}", format.mime) }
            writeDocument(context, listOf(chapter), format, quality, target)
        }
    }

    private suspend fun writeDocument(
        context: Context,
        chapters: List<LibraryChapter>,
        format: ExportFormat,
        quality: PdfQuality,
        target: Uri,
    ) {
        var writing = false
        try {
            val ready = chapters.singleOrNull()?.let { savedAs(it, format) }
            if (ready != null) {
                writing = true
                copy(context, ready, target)
                return
            }
            val built = File(File(context.cacheDir, EXPORT_DIR), "${UUID.randomUUID()}.${format.extension}")
            try {
                val pages = chapters.flatMap { ChapterPages.files(context, it) }
                when (format) {
                    ExportFormat.CBZ -> ChapterFiles.exportCbzFromFiles(pages, built)
                    ExportFormat.PDF -> ChapterFiles.exportPdfFromFiles(pages, built, quality)
                }
                writing = true
                copy(context, built, target)
            } finally {
                if (built.exists() && !built.delete()) Log.w(TAG, "Could not delete ${built.path}")
            }
        } catch (e: IOException) {
            discard(context, target, writing)
            throw e
        } catch (e: CancellationException) {
            discard(context, target, writing)
            throw e
        }
    }

    /** The chapter's own file when it was downloaded as [format]; null when it has to be built. */
    private fun savedAs(
        chapter: LibraryChapter,
        format: ExportFormat,
    ): File? {
        val path =
            when (format) {
                ExportFormat.CBZ -> chapter.cbzPath
                ExportFormat.PDF -> chapter.pdfPath
            }
        return path.takeIf { it.isNotEmpty() }?.let(::File)
    }

    private suspend fun copy(
        context: Context,
        source: File,
        target: Uri,
    ) = withContext(Dispatchers.IO) {
        documentCall {
            val output = context.contentResolver.openOutputStream(target) ?: throw IOException("Could not open $target")
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
        }
    }

    private fun createDocument(
        context: Context,
        folder: Uri,
        name: String,
        mime: String,
    ): Uri =
        documentCall {
            val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
            DocumentsContract.createDocument(context.contentResolver, parent, mime, name)
        } ?: throw IOException("Could not create $name")

    /** The name the file ended up with (the user may have changed it), or "" when the provider does not tell. */
    private fun displayName(
        context: Context,
        document: Uri,
    ): String =
        try {
            documentCall {
                query(context, document, OpenableColumns.DISPLAY_NAME)
            }.orEmpty()
        } catch (e: IOException) {
            Log.w(TAG, "No name for $document", e)
            ""
        }

    private fun query(
        context: Context,
        document: Uri,
        column: String,
    ): String? =
        context.contentResolver.query(document, arrayOf(column), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    /** Deletes [document] when it was [written] to or is still the empty file the picker made. */
    private fun discard(
        context: Context,
        document: Uri,
        written: Boolean,
    ) {
        try {
            val unfinished = written || documentCall { query(context, document, OpenableColumns.SIZE) }?.toLongOrNull() == 0L
            if (unfinished) documentCall { DocumentsContract.deleteDocument(context.contentResolver, document) }
        } catch (e: IOException) {
            Log.w(TAG, "Could not delete the unfinished file $document", e)
        }
    }

    /** Document providers report problems with several exception types; callers only handle [IOException]. */
    private inline fun <T> documentCall(block: () -> T): T =
        try {
            block()
        } catch (e: SecurityException) {
            throw IOException("No access to the chosen place", e)
        } catch (e: IllegalArgumentException) {
            throw IOException("The chosen place cannot store the file", e)
        } catch (e: IllegalStateException) {
            throw IOException("The chosen place did not answer", e)
        } catch (e: UnsupportedOperationException) {
            throw IOException("The chosen place cannot store files", e)
        }
}
