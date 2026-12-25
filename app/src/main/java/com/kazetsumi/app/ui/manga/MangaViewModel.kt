package com.kazetsumi.app.ui.manga

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.download.DownloadRequest
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.library.LibraryManga
import com.kazetsumi.app.library.MangaChapter
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.library.ReadingProgress
import com.kazetsumi.app.library.RecentManga
import com.kazetsumi.app.ui.components.chapterLabeler
import com.kazetsumi.source.api.MangaDetails
import com.kazetsumi.source.api.MangaSource
import com.kazetsumi.source.api.SourceChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Where a manga page was opened from. */
sealed interface MangaTarget {
    /** A title of a native Browse source. */
    data class Source(
        val source: String,
        val id: String,
    ) : MangaTarget

    /** A Library entry. */
    data class Saved(
        val key: String,
    ) : MangaTarget

    /** Any link gallery-dl supports (pasted, shared, or from the browser). */
    data class Link(
        val url: String,
    ) : MangaTarget
}

/** Whether gallery-dl can download a licensed title's chapters from the publisher's site. */
enum class PublisherSupport { NONE, CHECKING, SUPPORTED, UNSUPPORTED }

/** Why the chapter list could not be loaded. */
sealed interface MangaError {
    data class Source(
        val name: String,
        val message: String,
    ) : MangaError

    data class Link(
        val failure: EngineFailure,
    ) : MangaError
}

/** What the site offers; the page adds downloads and read marks from the Library. */
data class MangaState(
    /** Null until the title is known. */
    val ref: MangaRef? = null,
    val sourceId: String = "",
    val details: MangaDetails? = null,
    /** Chapters the site lists, newest first: source-hosted ones, or a publisher's once gallery-dl supports it. */
    val online: List<MangaChapter> = emptyList(),
    /** Chapters that only link to a publisher's site. */
    val external: List<SourceChapter> = emptyList(),
    val publisher: PublisherSupport = PublisherSupport.NONE,
    val loading: Boolean = false,
    /** True once the site answered, also with an empty list. */
    val loaded: Boolean = false,
    val error: MangaError? = null,
    val language: String = "",
    /** A chapter link was queued straight away; the screen closes itself. */
    val queuedChapter: String? = null,
) {
    val fromPublisher get() = publisher == PublisherSupport.SUPPORTED
}

class MangaViewModel(
    private val container: AppContainer,
    target: MangaTarget,
) : ViewModel() {
    private val label = chapterLabeler(container.context)
    private val saved: LibraryManga? = savedFor(target)
    private val source: MangaSource? =
        when (target) {
            is MangaTarget.Source -> container.source(target.source)
            else -> saved?.takeIf { it.sourceId.isNotEmpty() }?.let { container.source(it.site) }
        }
    private val sourceId =
        when (target) {
            is MangaTarget.Source -> target.id
            else -> saved?.sourceId.orEmpty()
        }

    /** What gallery-dl lists when no native source has this manga. */
    private val link = if (target is MangaTarget.Link) target.url else saved?.url.orEmpty()

    /** False when the chapters come from gallery-dl, which only checks a Library entry on request. */
    val hasSource = source != null || target is MangaTarget.Source
    val canCheckLink = !hasSource && link.isNotEmpty()

    private val _state =
        MutableStateFlow(
            MangaState(
                ref = saved?.let { MangaRef(it.key, it.title, it.site, it.url, it.coverUrl) },
                sourceId = sourceId,
                language = container.settings.language.value,
            ),
        )
    val state: StateFlow<MangaState> = _state.asStateFlow()

    init {
        when {
            target is MangaTarget.Source && source == null ->
                _state.update { it.copy(error = MangaError.Source(target.source, "not in the installed source pack")) }
            source != null || target is MangaTarget.Link -> load()
        }
    }

    private fun savedFor(target: MangaTarget): LibraryManga? {
        val library = container.library.manga.value
        return when (target) {
            is MangaTarget.Saved -> library.firstOrNull { it.key == target.key }
            is MangaTarget.Source -> library.firstOrNull { it.site == target.source && it.sourceId == target.id }
            is MangaTarget.Link -> library.firstOrNull { it.url == target.url && container.source(it.site) == null }
        }
    }

    fun load() {
        if (_state.value.loading) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            if (source != null) loadSource(source) else loadLink()
            _state.update { it.copy(loading = false) }
        }
    }

    private suspend fun loadSource(source: MangaSource) {
        try {
            val details = withContext(Dispatchers.IO) { source.details(sourceId) }
            val summary = details.summary
            val ref = MangaRef(MangaRef.keyFor(source.key, summary.url), summary.title, source.key, summary.url, summary.coverUrl)
            _state.update { it.copy(details = details, ref = ref) }
            container.recent.add(RecentManga(source.key, sourceId, summary.title, summary.coverUrl))
            val feed = withContext(Dispatchers.IO) { source.chapters(sourceId, _state.value.language) }
            _state.update { it.copy(online = rows(feed.hosted), external = feed.external, loaded = true, loading = false) }
            container.library.clearNewChapters(ref.key)
            if (feed.hosted.isEmpty() && feed.external.isNotEmpty()) checkPublisher(feed.external)
        } catch (e: IOException) {
            Log.w(TAG, "Could not load $sourceId from ${source.key}", e)
            _state.update { it.copy(error = MangaError.Source(source.name, e.message.orEmpty())) }
        }
    }

    private suspend fun loadLink() {
        val list = container.engine.listChapters(link, container.engineOptions())
        val ref = _state.value.ref ?: MangaRef(MangaRef.keyFor(list.site, link), list.mangaTitle, list.site, link, null)
        val chapters =
            list.chapters.map {
                MangaChapter(
                    it.url,
                    label("", it.number, it.title),
                    it.number,
                    it.language,
                    pages = it.pageCount,
                    publishedAt = it.publishedAt,
                )
            }
        _state.update {
            it.copy(ref = ref, online = chapters, loaded = list.failure == null, error = list.failure?.let(MangaError::Link))
        }
        // A link to one chapter downloads at once; there is nothing to choose.
        if (list.isSingleChapter && saved == null) {
            download(chapters)
            _state.update { it.copy(queuedChapter = chapters.first().label) }
        }
    }

    /** Asks gallery-dl whether it supports the publisher's site; if so, those chapters become downloadable. */
    private suspend fun checkPublisher(external: List<SourceChapter>) {
        _state.update { it.copy(publisher = PublisherSupport.CHECKING) }
        val url = external.first().url
        val supported =
            try {
                val probe = container.engine.probe(url, container.engineOptions())
                Log.i(TAG, "Publisher link $url: supported=${probe.supported} site=${probe.site}")
                probe.supported
            } catch (e: IOException) {
                Log.w(TAG, "Could not check publisher link $url", e)
                false
            }
        _state.update {
            if (supported) {
                it.copy(publisher = PublisherSupport.SUPPORTED, online = rows(external))
            } else {
                it.copy(publisher = PublisherSupport.UNSUPPORTED)
            }
        }
    }

    private fun rows(chapters: List<SourceChapter>) =
        chapters.map {
            MangaChapter(
                url = it.url,
                label = label(it.volume, it.number, it.title),
                number = it.number,
                language = it.language,
                group = it.group,
                pages = it.pages,
                publishedAt = it.publishedAt,
            )
        }

    /** Queues the chapters that are not downloaded yet, oldest first; returns how many were added. */
    fun download(newestFirst: List<MangaChapter>): Int {
        val ref = _state.value.ref ?: return 0
        val requests =
            newestFirst
                .filterNot { it.isDownloaded }
                .reversed()
                .map { DownloadRequest(it.url, it.label, ref, sourceId = sourceId, language = it.language) }
        container.enqueue(requests)
        return requests.size
    }

    /**
     * Queues up to [count] unread chapters that are not downloaded yet, continuing after the newest
     * chapter already read; returns how many were added.
     */
    fun downloadNextUnread(
        chapters: List<MangaChapter>,
        count: Int,
        isRead: (String) -> Boolean,
    ): Int {
        val byUrl = chapters.associateBy { it.url }
        val urls =
            ReadingProgress.nextUnread(
                newestFirst = chapters.map { it.url },
                isRead = isRead,
                isDownloaded = { byUrl[it]?.isDownloaded == true },
                count = count,
            )
        return download(urls.mapNotNull(byUrl::get).reversed())
    }

    private companion object {
        const val TAG = "Manga"
    }
}
