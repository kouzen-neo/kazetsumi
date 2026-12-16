package com.kazetsumi.app.ui.browse

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.download.DownloadRequest
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.library.ReadingProgress
import com.kazetsumi.source.api.MangaDetails
import com.kazetsumi.source.api.SourceChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Whether gallery-dl can download a licensed title's chapters from the publisher's site. */
enum class PublisherSupport { NONE, CHECKING, SUPPORTED, UNSUPPORTED }

data class MangaDetailState(
    val details: MangaDetails? = null,
    /** What the list shows: source-hosted chapters, or publisher chapters once gallery-dl supports them. */
    val chapters: List<SourceChapter> = emptyList(),
    /** Chapters that only link to a publisher's site. */
    val external: List<SourceChapter> = emptyList(),
    val publisher: PublisherSupport = PublisherSupport.NONE,
    val selected: Set<String> = emptySet(),
    val loading: Boolean = true,
    val error: String? = null,
    val language: String = "",
) {
    val fromPublisher get() = publisher == PublisherSupport.SUPPORTED
}

class MangaDetailViewModel(
    private val container: AppContainer,
    sourceKey: String,
    private val id: String,
) : ViewModel() {
    private val sourceKey = sourceKey
    private val source = container.source(sourceKey)
    private val _state = MutableStateFlow(MangaDetailState(language = container.settings.language.value))
    val state: StateFlow<MangaDetailState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            if (source == null) {
                // The source pack that had this source was removed or no longer has it.
                _state.update { it.copy(loading = false, error = "$sourceKey is not in the installed source pack") }
                return@launch
            }
            try {
                val details = withContext(Dispatchers.IO) { source.details(id) }
                _state.update { it.copy(details = details) }
                val feed = withContext(Dispatchers.IO) { source.chapters(id, _state.value.language) }
                _state.update { it.copy(chapters = feed.hosted, external = feed.external, loading = false) }
                if (feed.hosted.isEmpty() && feed.external.isNotEmpty()) checkPublisher(feed.external)
            } catch (e: IOException) {
                _state.update { it.copy(loading = false, error = e.message.orEmpty()) }
            }
        }
    }

    /** Asks gallery-dl whether it supports the publisher's site; if so, those chapters become downloadable. */
    private suspend fun checkPublisher(external: List<SourceChapter>) {
        _state.update { it.copy(publisher = PublisherSupport.CHECKING) }
        val link = external.first().url
        val supported =
            try {
                val probe = container.engine.probe(link, container.engineOptions())
                Log.i(TAG, "Publisher link $link: supported=${probe.supported} site=${probe.site}")
                probe.supported
            } catch (e: IOException) {
                Log.w(TAG, "Could not check publisher link $link", e)
                false
            }
        _state.update {
            if (supported) {
                it.copy(publisher = PublisherSupport.SUPPORTED, chapters = external)
            } else {
                it.copy(publisher = PublisherSupport.UNSUPPORTED)
            }
        }
    }

    fun toggle(url: String) = _state.update { it.copy(selected = if (url in it.selected) it.selected - url else it.selected + url) }

    fun selectAll(all: Boolean) = _state.update { s -> s.copy(selected = if (all) s.chapters.map { it.url }.toSet() else emptySet()) }

    fun mangaRef(): MangaRef? {
        val summary = _state.value.details?.summary ?: return null
        return MangaRef(MangaRef.keyFor(sourceKey, summary.url), summary.title, sourceKey, summary.url, summary.coverUrl)
    }

    suspend fun toggleBookmark(): Boolean? {
        val ref = mangaRef() ?: return null
        return container.library.toggleBookmark(ref, sourceId = id)
    }

    /** Queues the selected chapters, oldest first; returns how many were added. */
    fun download(label: (SourceChapter) -> String): Int {
        val current = _state.value
        val added = queue(current.chapters.filter { it.url in current.selected }.reversed(), label)
        _state.update { it.copy(selected = emptySet()) }
        return added
    }

    /**
     * Queues up to [count] unread chapters that are not downloaded yet, continuing after the newest
     * chapter already read; returns how many were added.
     */
    fun downloadNextUnread(
        count: Int,
        readUrls: Set<String>,
        label: (SourceChapter) -> String,
    ): Int {
        val chapters = _state.value.chapters
        val urls =
            ReadingProgress.nextUnread(
                newestFirst = chapters.map { it.url },
                isRead = { it in readUrls },
                isDownloaded = { container.library.findChapter(it) != null },
                count = count,
            )
        val byUrl = chapters.associateBy { it.url }
        return queue(urls.mapNotNull(byUrl::get), label)
    }

    private fun queue(
        oldestFirst: List<SourceChapter>,
        label: (SourceChapter) -> String,
    ): Int {
        val ref = mangaRef() ?: return 0
        val requests = oldestFirst.map { DownloadRequest(it.url, label(it), ref, sourceId = id, language = it.language) }
        container.enqueue(requests)
        return requests.size
    }

    private companion object {
        const val TAG = "MangaDetail"
    }
}
