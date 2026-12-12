package com.kazetsumi.app.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.kazetsumi.app.R
import com.kazetsumi.app.library.CbzPages
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.PdfPages
import com.kazetsumi.app.library.PdfQuality
import java.io.File
import java.io.IOException

/** Hands downloaded chapters to a translator app or any other app. */
object ShareActions {
    private const val TAG = "ShareActions"
    private const val EXPORT_DIR = "exports"

    /** Optional metadata extras passed on share intents; apps that do not read them ignore them. */
    private const val EXTRA_SERIES_TITLE = "com.kzkt.extra.SERIES_TITLE"
    private const val EXTRA_CHAPTER_TITLE = "com.kzkt.extra.CHAPTER_TITLE"
    private const val EXTRA_COVER_URL = "com.kzkt.extra.COVER_URL"
    private const val EXTRA_SOURCE_LANGUAGE = "com.kzkt.extra.SOURCE_LANGUAGE"

    /** Kazeko release and debug builds; the release build is preferred. */
    private val KAZEKO_PACKAGES = listOf("com.kzkt.app", "com.kzkt.app.debug")

    /** Kazeko's website, opened when someone taps Translate without Kazeko installed. */
    const val KAZEKO_SITE = "https://kazeko.kouzen.my.id"

    fun isKazekoInstalled(context: Context): Boolean = installedKazeko(context) != null

    /**
     * Sends the chapter's pages to Kazeko, which accepts several images in one share. The manga
     * title, chapter label, cover URL, and source language go along as optional extras; other
     * apps ignore them.
     */
    suspend fun sendToKazeko(
        context: Context,
        chapter: LibraryChapter,
        seriesTitle: String,
        coverUrl: String?,
    ): Boolean {
        val pageFiles = chapterPageFiles(context, chapter)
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
                chapter.language.takeIf { it.isNotBlank() }?.let { putExtra(EXTRA_SOURCE_LANGUAGE, it) }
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
     * Builds one file per chapter in the cache (or reuses an existing PDF/CBZ) and shares them
     * together. Throws IOException when a chapter has no readable pages.
     */
    suspend fun shareChapters(
        context: Context,
        chapters: List<Pair<LibraryChapter, String>>,
        format: ExportFormat,
        pdfQuality: PdfQuality = PdfQuality.BALANCED,
    ) {
        if (chapters.isEmpty()) return
        val uris =
            ArrayList(
                chapters.map { (chapter, name) ->
                    val safeName = sanitize(name)
                    val target = File(File(context.cacheDir, EXPORT_DIR), "$safeName.${format.extension}")
                    val file =
                        when (format) {
                            ExportFormat.CBZ ->
                                when {
                                    chapter.isCbz ->
                                        File(chapter.cbzPath).also { if (!it.isFile) throw IOException("CBZ file not found") }
                                    chapter.isPdf ->
                                        ChapterFiles.exportCbzFromFiles(PdfPages.extractPages(context, chapter.pdfPath), target)
                                    else -> ChapterFiles.exportCbz(chapter.directory, target)
                                }
                            ExportFormat.PDF ->
                                when {
                                    chapter.isPdf ->
                                        File(chapter.pdfPath).also { if (!it.isFile) throw IOException("PDF file not found") }
                                    chapter.isCbz ->
                                        ChapterFiles.exportPdfFromFiles(CbzPages.extractPages(context, chapter.cbzPath), target, pdfQuality)
                                    else -> ChapterFiles.exportPdf(chapter.directory, target, pdfQuality)
                                }
                        }
                    uri(context, file)
                },
            )
        shareUris(context, uris, format.mime)
    }

    /** Combines [chapters] (in order) into a single volume PDF or CBZ file and opens the share sheet. */
    suspend fun mergeAndShareChapters(
        context: Context,
        chapters: List<LibraryChapter>,
        volumeName: String,
        format: ExportFormat,
        pdfQuality: PdfQuality = PdfQuality.BALANCED,
    ) {
        if (chapters.isEmpty()) return
        val allPages = chapters.flatMap { chapterPageFiles(context, it) }
        if (allPages.isEmpty()) throw IOException("No readable pages to merge")
        val target = File(File(context.cacheDir, EXPORT_DIR), "${sanitize(volumeName)}.${format.extension}")
        val file =
            when (format) {
                ExportFormat.CBZ -> ChapterFiles.exportCbzFromFiles(allPages, target)
                ExportFormat.PDF -> ChapterFiles.exportPdfFromFiles(allPages, target, pdfQuality)
            }
        shareUris(context, arrayListOf(uri(context, file)), format.mime)
    }

    private suspend fun chapterPageFiles(
        context: Context,
        chapter: LibraryChapter,
    ): List<File> =
        when {
            chapter.isPdf -> PdfPages.extractPages(context, chapter.pdfPath)
            chapter.isCbz -> CbzPages.extractPages(context, chapter.cbzPath)
            else -> ChapterFiles.pages(chapter.directory)
        }

    private fun shareUris(
        context: Context,
        uris: ArrayList<Uri>,
        mime: String,
    ) {
        val intent =
            if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }.apply {
                type = mime
                clipData = clip(uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun sanitize(name: String): String = name.replace(Regex("[^A-Za-z0-9 ._-]"), "_").take(MAX_NAME_LENGTH).ifBlank { "chapter" }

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
