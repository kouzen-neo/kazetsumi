package com.kazetsumi.app.download

import android.content.Context
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.kazetsumi.app.KazetsumiApplication
import com.kazetsumi.app.engine.EngineEvent
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.MangaRef

/** Downloads one chapter in a foreground service and records it in the Library. */
class DownloadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as KazetsumiApplication).container
        val url = inputData.getString(DownloadKeys.URL) ?: return Result.failure()
        val chapterLabel = inputData.getString(DownloadKeys.CHAPTER_LABEL).orEmpty()
        val manga =
            MangaRef(
                key = inputData.getString(DownloadKeys.MANGA_KEY).orEmpty(),
                title = inputData.getString(DownloadKeys.MANGA_TITLE).orEmpty(),
                site = inputData.getString(DownloadKeys.MANGA_SITE).orEmpty(),
                url = inputData.getString(DownloadKeys.MANGA_URL).orEmpty(),
                coverUrl = inputData.getString(DownloadKeys.MANGA_COVER),
            )
        val title = DownloadRequest(url, chapterLabel, manga).title
        val notifier = container.notifier

        setForeground(notifier.progress(id, title, 0, 0))

        var pages = 0
        var directory = ""
        var failure: EngineFailure? = null
        var lastReport = 0L
        val public = container.settings.saveToDownloads.value
        val root = DownloadPaths.root(applicationContext, public)
        val shared = DownloadPaths.isShared(root)
        container.engine
            .download(
                url,
                root,
                DownloadPaths.archive(applicationContext, public),
                container.engineOptions(),
                sharedStorage = shared,
            ).collect { event ->
                when (event) {
                    is EngineEvent.Directory -> directory = event.path
                    is EngineEvent.Page -> {
                        if (event.ok) pages++
                        // Index each page as it lands so it shows in file pickers right away.
                        if (shared && event.path.isNotEmpty()) MediaIndex.scan(applicationContext, listOf(event.path))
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

        if (failure == null && directory.isNotEmpty() && manga.key.isNotEmpty()) {
            container.library.recordChapter(
                manga,
                LibraryChapter(url, chapterLabel, directory, pages, System.currentTimeMillis()),
            )
        }
        notifier.result(id, title, pages, failure)
        // Success even when the engine failed, so the next chapter in the queue still runs;
        // the cause travels in the output data.
        return Result.success(
            workDataOf(
                DownloadKeys.PAGES_DONE to pages,
                DownloadKeys.ERROR_KIND to failure?.kind?.name,
                DownloadKeys.ERROR_MESSAGE to failure?.message,
            ),
        )
    }

    private companion object {
        const val REPORT_INTERVAL_MS = 500L
    }
}
