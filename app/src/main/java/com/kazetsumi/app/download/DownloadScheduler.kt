package com.kazetsumi.app.download

import android.content.Context
import androidx.core.content.edit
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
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

    /** Stopped by Pause all; Resume all queues it again. */
    data object Paused : DownloadState

    val active get() = this is Queued || this is Running
    val retryable get() = this is Failed || this is Cancelled || this is Paused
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
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Work ids stopped by [pauseAll]; they show as paused instead of cancelled. */
    private val paused = MutableStateFlow(prefs.getStringSet(PAUSED_KEY, emptySet()).orEmpty())

    /** Work ids replaced by a resumed, retried, or started-now copy; left out of [items]. */
    private val hidden = MutableStateFlow(prefs.getStringSet(HIDDEN_KEY, emptySet()).orEmpty())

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

    /** Stops every queued and running download and remembers them for [resumeAll]. */
    fun pauseAll(items: List<DownloadItem>) {
        val ids = items.filter { it.state.active && it.request != null }.map { it.id.toString() }
        save(PAUSED_KEY, paused, paused.value + ids)
        cancelAll()
    }

    /** Queues every paused download again, in the order they were added. */
    fun resumeAll(
        items: List<DownloadItem>,
        wifiOnly: Boolean,
        parallelism: Int,
    ) {
        val toResume = items.filter { it.state is DownloadState.Paused }
        replace(toResume, wifiOnly, parallelism)
        save(PAUSED_KEY, paused, paused.value - toResume.map { it.id.toString() }.toSet())
    }

    /** Queues [item] again and hides the failed, cancelled, or paused entry. */
    fun retry(
        item: DownloadItem,
        wifiOnly: Boolean,
        parallelism: Int,
    ) {
        replace(listOf(item), wifiOnly, parallelism)
        save(PAUSED_KEY, paused, paused.value - item.id.toString())
    }

    /**
     * Downloads a queued chapter right away in its own lane. The queued entry is hidden; when its
     * turn comes, gallery-dl finds the files already there and finishes at once.
     */
    fun startNow(
        item: DownloadItem,
        wifiOnly: Boolean,
    ) {
        val request = item.request ?: return
        workManager.beginUniqueWork(NOW_QUEUE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, buildWork(request, wifiOnly)).enqueue()
        save(HIDDEN_KEY, hidden, hidden.value + item.id.toString())
    }

    private fun replace(
        items: List<DownloadItem>,
        wifiOnly: Boolean,
        parallelism: Int,
    ) {
        val requests = items.mapNotNull { it.request }
        if (requests.isEmpty()) return
        enqueue(requests, wifiOnly, parallelism)
        save(HIDDEN_KEY, hidden, hidden.value + items.map { it.id.toString() })
    }

    private fun save(
        key: String,
        flow: MutableStateFlow<Set<String>>,
        value: Set<String>,
    ) {
        prefs.edit { putStringSet(key, value) }
        flow.value = value
    }

    fun cancelAll() {
        workManager.cancelUniqueWork(QUEUE_NAME)
        workManager.cancelUniqueWork(NOW_QUEUE_NAME)
        for (lane in 1 until MAX_PARALLEL) {
            workManager.cancelUniqueWork("$QUEUE_NAME-$lane")
        }
    }

    /** Forgets finished, failed and cancelled downloads. */
    fun clearFinished() {
        workManager.pruneWork()
        save(HIDDEN_KEY, hidden, emptySet())
        save(PAUSED_KEY, paused, emptySet())
    }

    fun items(): Flow<List<DownloadItem>> =
        combine(workManager.getWorkInfosByTagFlow(TAG), paused, hidden) { infos, pausedIds, hiddenIds ->
            infos
                .filterNot { it.id.toString() in hiddenIds }
                .sortedBy { info -> info.tags.firstOrNull { it.startsWith(ORDER_TAG) } }
                .map { info ->
                    val item = info.toItem()
                    if (item.state is DownloadState.Cancelled && info.id.toString() in pausedIds) {
                        item.copy(state = DownloadState.Paused)
                    } else {
                        item
                    }
                }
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
        const val NOW_QUEUE_NAME = "downloads-now"
        const val PREFS = "downloads"
        const val PAUSED_KEY = "paused_ids"
        const val HIDDEN_KEY = "hidden_ids"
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
