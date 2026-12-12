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
    const val CHAPTER_LANGUAGE = "chapter_language"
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
    val language: String = "",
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
    val retryable get() = this is Failed || this is Cancelled
}

data class DownloadItem(
    val id: UUID,
    val title: String,
    val state: DownloadState,
    /** Manga and chapter apart, and the cover, for the Downloads list (blank for older downloads). */
    val series: String = "",
    val chapter: String = "",
    val coverUrl: String = "",
    /** Original request data when available, allowing one-tap Retry on failed or cancelled items. */
    val request: DownloadRequest? = null,
)

/** Chapters download in up to [MAX_PARALLEL] concurrent WorkManager chains. */
class DownloadScheduler(
    context: Context,
) {
    private val workManager = WorkManager.getInstance(context)
    private var nextLane = 0

    fun enqueue(
        requests: List<DownloadRequest>,
        wifiOnly: Boolean,
        parallelism: Int = 1,
    ) {
        if (requests.isEmpty()) return
        val lanes = parallelism.coerceIn(1, MAX_PARALLEL)
        val grouped = Array(lanes) { mutableListOf<OneTimeWorkRequest>() }
        requests.forEach { req ->
            val lane = nextLane % lanes
            nextLane = (nextLane + 1) % MAX_PARALLEL
            grouped[lane] += buildWork(req, wifiOnly)
        }
        grouped.forEachIndexed { lane, works ->
            if (works.isEmpty()) return@forEachIndexed
            val queueName = if (lane == 0) QUEUE_NAME else "$QUEUE_NAME-$lane"
            var chain = workManager.beginUniqueWork(queueName, ExistingWorkPolicy.APPEND_OR_REPLACE, works.first())
            for (work in works.drop(1)) chain = chain.then(work)
            chain.enqueue()
        }
    }

    fun cancel(id: UUID) {
        workManager.cancelWorkById(id)
    }

    fun cancelAll() {
        workManager.cancelUniqueWork(QUEUE_NAME)
        for (lane in 1 until MAX_PARALLEL) {
            workManager.cancelUniqueWork("$QUEUE_NAME-$lane")
        }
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
                    DownloadKeys.CHAPTER_LANGUAGE to request.language,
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
            .addTag(URL_TAG + request.url)
            .addTag(SITE_TAG + request.manga.site)
            .addTag(MANGA_URL_TAG + request.manga.url)
            .apply {
                request.manga.coverUrl
                    ?.takeIf { it.isNotBlank() }
                    ?.let { addTag(COVER_TAG + it) }
                request.sourceId
                    .takeIf { it.isNotBlank() }
                    ?.let { addTag(SOURCE_ID_TAG + it) }
                request.language
                    .takeIf { it.isNotBlank() }
                    ?.let { addTag(LANG_TAG + it) }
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
        val series = tag(SERIES_TAG)
        val chapter = tag(CHAPTER_TAG)
        val coverUrl = tag(COVER_TAG)
        val url = tag(URL_TAG)
        val site = tag(SITE_TAG)
        val mangaUrl = tag(MANGA_URL_TAG)
        val request =
            if (url.isNotEmpty()) {
                val ref =
                    MangaRef(
                        key = MangaRef.keyFor(site, mangaUrl),
                        title = series,
                        site = site,
                        url = mangaUrl,
                        coverUrl = coverUrl.ifBlank { null },
                    )
                DownloadRequest(url, chapter, ref, sourceId = tag(SOURCE_ID_TAG), language = tag(LANG_TAG))
            } else {
                null
            }
        return DownloadItem(id, title, state, series = series, chapter = chapter, coverUrl = coverUrl, request = request)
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
        const val MAX_PARALLEL = 3
        const val TAG = "download"
        const val TITLE_TAG = "title:"
        const val SERIES_TAG = "series:"
        const val CHAPTER_TAG = "chapter:"
        const val COVER_TAG = "cover:"
        const val URL_TAG = "url:"
        const val SITE_TAG = "site:"
        const val MANGA_URL_TAG = "manga_url:"
        const val SOURCE_ID_TAG = "source_id:"
        const val LANG_TAG = "lang:"
        const val ORDER_TAG = "order:"
        const val ORDER_DIGITS = 15
    }
}
