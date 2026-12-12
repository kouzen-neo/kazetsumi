package com.kazetsumi.app.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.kazetsumi.app.R
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.PdfPages
import java.io.File
import java.io.IOException

/** Hands downloaded chapters to Kazeko or any other app. */
object ShareActions {
    private const val TAG = "ShareActions"
    private const val EXPORT_DIR = "exports"

    /** Extras Kazeko reads from a share (its own names, defined on the Kazeko side). */
    private const val EXTRA_SERIES_TITLE = "com.kzkt.extra.SERIES_TITLE"
    private const val EXTRA_CHAPTER_TITLE = "com.kzkt.extra.CHAPTER_TITLE"
    private const val EXTRA_COVER_URL = "com.kzkt.extra.COVER_URL"

    /** Kazeko release and debug builds; the release build is preferred. */
    private val KAZEKO_PACKAGES = listOf("com.kzkt.app", "com.kzkt.app.debug")

    /** Kazeko's website, opened when someone taps Translate without Kazeko installed. */
    const val KAZEKO_SITE = "https://kazeko.kouzen.my.id"

    fun isKazekoInstalled(context: Context): Boolean = installedKazeko(context) != null

    /**
     * Sends the chapter's pages to Kazeko, which accepts several images in one share. The manga
     * title, chapter label and cover URL go along as extras, so Kazeko's Library can file the
     * result under the right title with its cover; other apps ignore them.
     */
    suspend fun sendToKazeko(
        context: Context,
        chapter: LibraryChapter,
        seriesTitle: String,
        coverUrl: String?,
    ): Boolean {
        val pageFiles =
            if (chapter.isPdf) {
                PdfPages.extractPages(context, chapter.pdfPath)
            } else {
                ChapterFiles.pages(chapter.directory)
            }
        val uris = ArrayList(pageFiles.map { uri(context, it) })
        if (uris.isEmpty()) return false
        val intent =
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                clipData = clip(uris)
                putExtra(EXTRA_SERIES_TITLE, seriesTitle)
                putExtra(EXTRA_CHAPTER_TITLE, chapter.label)
                coverUrl?.let { putExtra(EXTRA_COVER_URL, it) }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        val kazeko = installedKazeko(context)
        if (kazeko != null) {
            intent.setPackage(kazeko)
            context.startActivity(intent)
            return true
        }
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.kazeko_missing)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return false
    }

    /** File types a chapter can be shared as. */
    enum class ExportFormat(
        val extension: String,
        val mime: String,
    ) {
        CBZ("cbz", "application/x-cbz"),
        PDF("pdf", "application/pdf"),
    }

    /**
     * Builds one file per chapter in the cache (or reuses an existing PDF) and shares them
     * together. Throws IOException when a chapter has no readable pages.
     */
    suspend fun shareChapters(
        context: Context,
        chapters: List<Pair<LibraryChapter, String>>,
        format: ExportFormat,
    ) {
        if (chapters.isEmpty()) return
        val uris =
            ArrayList(
                chapters.map { (chapter, name) ->
                    val safeName = name.replace(Regex("[^A-Za-z0-9 ._-]"), "_").take(MAX_NAME_LENGTH).ifBlank { "chapter" }
                    val target = File(File(context.cacheDir, EXPORT_DIR), "$safeName.${format.extension}")
                    val file =
                        when (format) {
                            ExportFormat.CBZ ->
                                if (chapter.isPdf) {
                                    ChapterFiles.exportCbzFromFiles(PdfPages.extractPages(context, chapter.pdfPath), target)
                                } else {
                                    ChapterFiles.exportCbz(chapter.directory, target)
                                }
                            ExportFormat.PDF ->
                                if (chapter.isPdf) {
                                    File(chapter.pdfPath).also { if (!it.isFile) throw IOException("PDF file not found") }
                                } else {
                                    ChapterFiles.exportPdf(chapter.directory, target)
                                }
                        }
                    uri(context, file)
                },
            )
        val intent =
            if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }.apply {
                type = format.mime
                clipData = clip(uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun installedKazeko(context: Context): String? =
        KAZEKO_PACKAGES.firstOrNull { name ->
            try {
                context.packageManager.getPackageInfo(name, 0)
                true
            } catch (e: PackageManager.NameNotFoundException) {
                Log.d(TAG, "$name not installed")
                false
            }
        }

    private fun uri(
        context: Context,
        file: File,
    ): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    private fun clip(uris: List<Uri>): ClipData {
        val clip = ClipData.newRawUri(null, uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        return clip
    }

    private const val MAX_NAME_LENGTH = 80
}
