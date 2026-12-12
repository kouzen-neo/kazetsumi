package com.kazetsumi.app.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.kazetsumi.app.engine.ErrorKind
import com.kazetsumi.app.library.MangaRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Keys of the work input, progress and output data. */
object DownloadKeys {
    const val URL = "url"
    const val CHAPTER_LABEL = "chapter_label"
    const val MANGA_KEY = "manga_key"
    const val MANGA_TITLE = "manga_title"
    const val MANGA_SITE = "manga_site"
    const val MANGA_URL = "manga_url"
    const val MANGA_COVER = "manga_cover"
    const val MANGA_SOURCE_ID = "manga_source_id"
    const val PAGE = "page"
    const val COUNT = "count"
    const val PAGES_DONE = "pages_done"
    const val ERROR_KIND = "error_kind"
    const val ERROR_MESSAGE = "error_message"
}

/** One chapter to download. Only short strings go into the work data (10 KB limit). */
data class DownloadRequest(
    val url: String,
    val chapterLabel: String,
    val manga: MangaRef,
    val sourceId: String = "",
) {
    val title get() = listOf(manga.title, chapterLabel).filter { it.isNotEmpty() }.joinToString(" · ")
}

sealed interface DownloadState {
    data object Queued : DownloadState

    data class Running(
        val page: Int,
        val count: Int,
    ) : DownloadState

    data class Done(
        val pages: Int,
    ) : DownloadState

    data class Failed(
        val kind: ErrorKind,
        val message: String,
    ) : DownloadState

    data object Cancelled : DownloadState

    val active get() = this is Queued || this is Running
}

data class DownloadItem(
    val id: UUID,
    val title: String,
    val state: DownloadState,
    /** Manga and chapter apart, and the cover, for the Downloads list (blank for older downloads). */
    val series: String = "",
    val chapter: String = "",
    val coverUrl: String = "",
)

/** Chapters download one after another in a single WorkManager chain. */
class DownloadScheduler(
    context: Context,
) {
    private val workManager = WorkManager.getInstance(context)

    fun enqueue(
        requests: List<DownloadRequest>,
        wifiOnly: Boolean,
    ) {
        val works = requests.map { buildWork(it, wifiOnly) }
        if (works.isEmpty()) return
        var chain = workManager.beginUniqueWork(QUEUE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, works.first())
        for (work in works.drop(1)) chain = chain.then(work)
        chain.enqueue()
    }

    fun cancel(id: UUID) {
        workManager.cancelWorkById(id)
    }

    fun cancelAll() {
        workManager.cancelUniqueWork(QUEUE_NAME)
    }

    /** Forgets finished, failed and cancelled downloads. */
    fun clearFinished() {
        workManager.pruneWork()
    }

    fun items(): Flow<List<DownloadItem>> =
        workManager.getWorkInfosByTagFlow(TAG).map { infos ->
            infos.sortedBy { info -> info.tags.firstOrNull { it.startsWith(ORDER_TAG) } }.map { it.toItem() }
        }

    private fun buildWork(
        request: DownloadRequest,
        wifiOnly: Boolean,
    ): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(
                workDataOf(
                    DownloadKeys.URL to request.url,
                    DownloadKeys.CHAPTER_LABEL to request.chapterLabel,
                    DownloadKeys.MANGA_KEY to request.manga.key,
                    DownloadKeys.MANGA_TITLE to request.manga.title,
                    DownloadKeys.MANGA_SITE to request.manga.site,
                    DownloadKeys.MANGA_URL to request.manga.url,
                    DownloadKeys.MANGA_COVER to request.manga.coverUrl,
                    DownloadKeys.MANGA_SOURCE_ID to request.sourceId,
                ),
            ).setConstraints(
                Constraints.Builder().setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED).build(),
            ).addTag(TAG)
            .addTag(TITLE_TAG + request.title)
            .addTag(SERIES_TAG + request.manga.title)
            .addTag(CHAPTER_TAG + request.chapterLabel)
            .apply {
                request.manga.coverUrl
                    ?.takeIf { it.isNotBlank() }
                    ?.let { addTag(COVER_TAG + it) }
            }.addTag(ORDER_TAG + System.currentTimeMillis().toString().padStart(ORDER_DIGITS, '0') + request.url.hashCode())
            .build()

    private fun WorkInfo.toItem(): DownloadItem {
        val title = tags.firstOrNull { it.startsWith(TITLE_TAG) }?.removePrefix(TITLE_TAG).orEmpty()
        val state =
            when (state) {
                WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> DownloadState.Queued
                WorkInfo.State.RUNNING ->
                    DownloadState.Running(progress.getInt(DownloadKeys.PAGE, 0), progress.getInt(DownloadKeys.COUNT, 0))
                WorkInfo.State.SUCCEEDED -> outputState()
                WorkInfo.State.FAILED -> DownloadState.Failed(ErrorKind.ENGINE, "")
                WorkInfo.State.CANCELLED -> DownloadState.Cancelled
            }

        fun tag(prefix: String) = tags.firstOrNull { it.startsWith(prefix) }?.removePrefix(prefix).orEmpty()
        return DownloadItem(id, title, state, series = tag(SERIES_TAG), chapter = tag(CHAPTER_TAG), coverUrl = tag(COVER_TAG))
    }

    private fun WorkInfo.outputState(): DownloadState {
        val kind = outputData.getString(DownloadKeys.ERROR_KIND)
        return if (kind == null) {
            DownloadState.Done(outputData.getInt(DownloadKeys.PAGES_DONE, 0))
        } else {
            DownloadState.Failed(
                ErrorKind.entries.firstOrNull { it.name == kind } ?: ErrorKind.UNKNOWN,
                outputData.getString(DownloadKeys.ERROR_MESSAGE).orEmpty(),
            )
        }
    }

    private companion object {
        const val QUEUE_NAME = "downloads"
        const val TAG = "download"
        const val TITLE_TAG = "title:"
        const val SERIES_TAG = "series:"
        const val CHAPTER_TAG = "chapter:"
        const val COVER_TAG = "cover:"
        const val ORDER_TAG = "order:"
        const val ORDER_DIGITS = 15
    }
}
