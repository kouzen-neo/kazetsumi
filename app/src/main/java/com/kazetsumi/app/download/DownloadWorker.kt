package com.kazetsumi.app.download

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.kazetsumi.app.KazetsumiApplication
import com.kazetsumi.app.engine.EngineEvent
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.engine.ErrorKind
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.LibraryStore
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.library.PdfQuality
import com.kazetsumi.app.settings.Settings
import java.io.File
import java.io.IOException

/** Downloads one chapter in a foreground service and records it in the Library. */
class DownloadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as KazetsumiApplication).container
        val url = inputData.getString(DownloadKeys.URL) ?: return Result.failure()
        val chapterLabel = inputData.getString(DownloadKeys.CHAPTER_LABEL).orEmpty()
        val language = inputData.getString(DownloadKeys.CHAPTER_LANGUAGE).orEmpty()
        val sourceId = inputData.getString(DownloadKeys.MANGA_SOURCE_ID).orEmpty()
        val manga =
            MangaRef(
                key = inputData.getString(DownloadKeys.MANGA_KEY).orEmpty(),
                title = inputData.getString(DownloadKeys.MANGA_TITLE).orEmpty(),
                site = inputData.getString(DownloadKeys.MANGA_SITE).orEmpty(),
                url = inputData.getString(DownloadKeys.MANGA_URL).orEmpty(),
                coverUrl = inputData.getString(DownloadKeys.MANGA_COVER),
            )
        val title = DownloadRequest(url, chapterLabel, manga, sourceId, language).title
        val notifier = container.notifier

        setForeground(notifier.progress(id, title, 0, 0))

        val public = container.settings.saveToDownloads.value
        val root = DownloadPaths.root(applicationContext, public)
        val shared = DownloadPaths.isShared(root)
        val format = container.settings.downloadFormat.value
        val isSingleFile = format == Settings.FORMAT_PDF || format == Settings.FORMAT_CBZ
        // PDF and CBZ downloads stage images in private cache so individual pages never enter the gallery.
        val staging = if (isSingleFile) DownloadPaths.stagingDir(applicationContext, id.toString()) else null
        val dest = staging?.apply { mkdirs() } ?: root
        val archive = if (isSingleFile) null else DownloadPaths.archive(applicationContext, public)

        var pages = 0
        var directory = ""
        var failure: EngineFailure? = null
        var lastReport = 0L

        try {
            container.engine
                .download(
                    url = url,
                    destination = dest,
                    archive = archive,
                    options = container.engineOptions(),
                    sharedStorage = shared && !isSingleFile,
                ).collect { event ->
                    when (event) {
                        is EngineEvent.Directory -> directory = event.path
                        is EngineEvent.Page -> {
                            if (event.ok) pages++
                            if (shared && !isSingleFile && event.path.isNotEmpty()) {
                                MediaIndex.scan(applicationContext, listOf(event.path))
                            }
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastReport >= REPORT_INTERVAL_MS || event.page == event.count) {
                                lastReport = now
                                setProgress(workDataOf(DownloadKeys.PAGE to event.page, DownloadKeys.COUNT to event.count))
                                setForeground(notifier.progress(id, title, event.page, event.count))
                            }
                        }
                        is EngineEvent.Result -> failure = event.failure
                        else -> Unit
                    }
                }

            val savedFiles = if (directory.isNotEmpty()) ChapterFiles.pages(directory) else emptyList()
            if (failure == null && savedFiles.isEmpty()) {
                failure = EngineFailure(ErrorKind.NOT_FOUND, "No pages were saved")
            }

            if (failure == null && manga.key.isNotEmpty()) {
                val pageCount = maxOf(pages, savedFiles.size)
                val now = System.currentTimeMillis()
                when (format) {
                    Settings.FORMAT_PDF -> {
                        val pdfTarget =
                            claimTarget(container.library, url) { taken ->
                                DownloadPaths.pdfTarget(root, manga.site, manga.title, chapterLabel, taken)
                            }
                        val quality = PdfQuality.fromSetting(container.settings.pdfQuality.value)
                        try {
                            ChapterFiles.exportPdf(directory, pdfTarget, quality)
                            if (shared) MediaIndex.scan(applicationContext, listOf(pdfTarget.path))
                            container.library.recordChapter(
                                ref = manga,
                                chapter =
                                    LibraryChapter(
                                        url = url,
                                        label = chapterLabel,
                                        directory = pdfTarget.parent.orEmpty(),
                                        pages = pageCount,
                                        downloadedAt = now,
                                        pdfPath = pdfTarget.path,
                                        language = language,
                                    ),
                                sourceId = sourceId,
                            )
                            pages = pageCount
                        } catch (e: IOException) {
                            Log.w(TAG, "PDF build failed for $title", e)
                            failure = EngineFailure(ErrorKind.ENGINE, e.message ?: "Could not create PDF")
                        } finally {
                            releaseTarget(pdfTarget)
                        }
                    }
                    Settings.FORMAT_CBZ -> {
                        val cbzTarget =
                            claimTarget(container.library, url) { taken ->
                                DownloadPaths.cbzTarget(root, manga.site, manga.title, chapterLabel, taken)
                            }
                        try {
                            ChapterFiles.exportCbz(directory, cbzTarget)
                            if (shared) MediaIndex.scan(applicationContext, listOf(cbzTarget.path))
                            container.library.recordChapter(
                                ref = manga,
                                chapter =
                                    LibraryChapter(
                                        url = url,
                                        label = chapterLabel,
                                        directory = cbzTarget.parent.orEmpty(),
                                        pages = pageCount,
                                        downloadedAt = now,
                                        cbzPath = cbzTarget.path,
                                        language = language,
                                    ),
                                sourceId = sourceId,
                            )
                            pages = pageCount
                        } catch (e: IOException) {
                            Log.w(TAG, "CBZ build failed for $title", e)
                            failure = EngineFailure(ErrorKind.ENGINE, e.message ?: "Could not create CBZ")
                        } finally {
                            releaseTarget(cbzTarget)
                        }
                    }
                    else -> {
                        container.library.recordChapter(
                            ref = manga,
                            chapter =
                                LibraryChapter(
                                    url = url,
                                    label = chapterLabel,
                                    directory = directory,
                                    pages = pageCount,
                                    downloadedAt = now,
                                    language = language,
                                ),
                            sourceId = sourceId,
                        )
                        pages = pageCount
                    }
                }
            }
        } finally {
            if (staging != null && !staging.deleteRecursively()) {
                Log.w(TAG, "Could not clean up staging folder ${staging.path}")
            }
        }

        notifier.result(id, title, pages, failure)
        return Result.success(
            workDataOf(
                DownloadKeys.PAGES_DONE to pages,
                DownloadKeys.ERROR_KIND to failure?.kind?.name,
                DownloadKeys.ERROR_MESSAGE to failure?.message,
            ),
        )
    }

    /**
     * Picks the file for the chapter at [url] with [choose], skipping files of other Library chapters
     * and of downloads that are being saved right now. Pair with [releaseTarget].
     */
    private fun claimTarget(
        library: LibraryStore,
        url: String,
        choose: (taken: (String) -> Boolean) -> File,
    ): File =
        synchronized(claimedPaths) {
            val saved =
                library.manga.value
                    .flatMap { it.chapters }
                    .filter { it.url != url }
                    .map { it.singleFilePath }
                    .toSet()
            choose { it in saved || it in claimedPaths }.also { claimedPaths += it.path }
        }

    private fun releaseTarget(target: File) {
        synchronized(claimedPaths) { claimedPaths -= target.path }
    }

    private companion object {
        const val TAG = "DownloadWorker"
        const val REPORT_INTERVAL_MS = 500L

        /** Files that parallel downloads are writing but have not recorded in the Library yet. */
        val claimedPaths = mutableSetOf<String>()
    }
}
