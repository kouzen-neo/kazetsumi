package com.kazetsumi.app.ui.browse

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.source.api.BrowseFilters
import com.kazetsumi.source.api.BrowseMode
import com.kazetsumi.source.api.MangaSource
import com.kazetsumi.source.api.MangaSummary
import com.kazetsumi.source.api.SeriesStatus
import com.kazetsumi.source.api.SourceFilters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class BrowseUiState(
    /** Key of the MangaSource shown. */
    val source: String = "",
    val mode: BrowseMode = BrowseMode.POPULAR,
    val query: String = "",
    val items: List<MangaSummary> = emptyList(),
    val loading: Boolean = false,
    val hasMore: Boolean = true,
    val error: String? = null,
    /** Titles the source lists but hosts no chapters of in the chosen language (usually licensed). */
    val licensed: Set<String> = emptySet(),
    /** Chosen in the filter sheet; cleared when the source changes, since genre ids differ. */
    val genres: Set<String> = emptySet(),
    val status: SeriesStatus? = null,
    /** What the filter sheet offers; loaded the first time it opens. */
    val filterOptions: SourceFilters? = null,
    val filterError: String? = null,
) {
    val filterCount get() = genres.size + if (status != null) 1 else 0
}

class BrowseViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _state = MutableStateFlow(BrowseUiState(source = container.settings.browseSource.value))
    val state: StateFlow<BrowseUiState> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var checkJob: Job? = null

    init {
        // Runs now and whenever a source pack is installed, updated or removed.
        viewModelScope.launch { container.packs.pack.collect { onPackChanged() } }
    }

    /** Keeps the chosen source if the pack still has it, else the pack's first one. */
    private fun onPackChanged() {
        val keys = container.sources.map { it.key }
        val key = _state.value.source.takeIf { it in keys } ?: keys.firstOrNull().orEmpty()
        resetTo(key)
    }

    fun setSource(key: String) {
        if (key == _state.value.source) return
        container.settings.browseSource.set(key)
        resetTo(key)
    }

    private fun resetTo(key: String) {
        restart {
            it.copy(
                source = key,
                licensed = emptySet(),
                genres = emptySet(),
                status = null,
                filterOptions = null,
                filterError = null,
            )
        }
    }

    /** Loads the genre list for the filter sheet, once per source. */
    fun loadFilters() {
        val current = _state.value
        if (current.filterOptions != null) return
        _state.update { it.copy(filterError = null) }
        viewModelScope.launch {
            try {
                val source = container.source(current.source) ?: return@launch
                val options = withContext(Dispatchers.IO) { source.filters(container.settings.showAdult.value) }
                _state.update { if (it.source == current.source) it.copy(filterOptions = options) else it }
            } catch (e: IOException) {
                Log.w(TAG, "Filter list failed for ${current.source}", e)
                _state.update { it.copy(filterError = e.message.orEmpty()) }
            }
        }
    }

    fun applyFilters(
        genres: Set<String>,
        status: SeriesStatus?,
    ) {
        if (genres == _state.value.genres && status == _state.value.status) return
        restart { it.copy(genres = genres, status = status) }
    }

    fun setMode(mode: BrowseMode) {
        if (mode == _state.value.mode && mode != BrowseMode.SEARCH) return
        restart { it.copy(mode = mode) }
    }

    fun onQueryChange(query: String) = _state.update { it.copy(query = query) }

    /** Runs a search from the history chips. */
    fun searchFor(query: String) {
        onQueryChange(query)
        search()
    }

    fun search() {
        if (_state.value.query.isBlank()) return setMode(BrowseMode.POPULAR)
        container.settings.rememberSearch(_state.value.query)
        restart { it.copy(mode = BrowseMode.SEARCH) }
    }

    fun retry() = loadMore()

    fun loadMore() {
        val current = _state.value
        if (current.loading || !current.hasMore) return
        _state.update { it.copy(loading = true, error = null) }
        loadJob =
            viewModelScope.launch {
                val filters =
                    BrowseFilters(container.settings.language.value, container.settings.showAdult.value, current.genres, current.status)
                val source = container.source(current.source)
                if (source == null) {
                    _state.update { it.copy(loading = false, hasMore = false) }
                    return@launch
                }
                try {
                    val page = withContext(Dispatchers.IO) { source.browse(current.mode, current.query, current.items.size, filters) }
                    _state.update { state ->
                        val known = state.items.map { it.id }.toSet()
                        state.copy(items = state.items + page.items.filterNot { it.id in known }, hasMore = page.hasMore, loading = false)
                    }
                    if (source.checksAvailability) checkAvailability(source, page.items.map { it.id }, filters.language)
                } catch (e: IOException) {
                    _state.update { it.copy(loading = false, error = e.message.orEmpty()) }
                }
            }
    }

    /**
     * Marks titles without source-hosted chapters, one small request at a time, well under the
     * API's rate limit. Runs after the page is shown, so the grid never waits for it.
     */
    private fun checkAvailability(
        source: MangaSource,
        ids: List<String>,
        language: String,
    ) {
        val previous = checkJob
        checkJob =
            viewModelScope.launch {
                previous?.join()
                for (id in ids) {
                    val hosted =
                        try {
                            withContext(Dispatchers.IO) { source.hasHostedChapters(id, language) }
                        } catch (e: IOException) {
                            Log.w(TAG, "Availability check failed for $id", e)
                            true
                        }
                    if (!hosted) _state.update { it.copy(licensed = it.licensed + id) }
                    delay(CHECK_INTERVAL_MS)
                }
            }
    }

    private fun restart(change: (BrowseUiState) -> BrowseUiState) {
        loadJob?.cancel()
        checkJob?.cancel()
        checkJob = null
        _state.update { change(it).copy(items = emptyList(), hasMore = true, loading = false, error = null) }
        loadMore()
    }

    private companion object {
        const val TAG = "Browse"

        /** About four requests a second; MangaDex, the source that checks, allows five. */
        const val CHECK_INTERVAL_MS = 250L
    }
}
