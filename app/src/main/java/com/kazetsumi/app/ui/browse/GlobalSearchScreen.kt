package com.kazetsumi.app.ui.browse

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.components.CenteredLoading
import com.kazetsumi.app.ui.components.CoverTile
import com.kazetsumi.app.ui.components.SearchField
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.theme.Dimens
import com.kazetsumi.source.api.BrowseFilters
import com.kazetsumi.source.api.BrowseMode
import com.kazetsumi.source.api.MangaSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Results of one source: loading, a list, or an error message. */
data class SourceResults(
    val key: String,
    val name: String,
    val loading: Boolean = true,
    val items: List<MangaSummary> = emptyList(),
    val error: String? = null,
)

data class GlobalSearchState(
    val query: String = "",
    val results: List<SourceResults> = emptyList(),
)

/** Sends one query to every installed source at once; each source fills its own row. */
class GlobalSearchViewModel(
    private val container: AppContainer,
    initialQuery: String,
) : ViewModel() {
    private val _state = MutableStateFlow(GlobalSearchState(query = initialQuery))
    val state: StateFlow<GlobalSearchState> = _state.asStateFlow()
    private val jobs = mutableListOf<Job>()

    init {
        if (initialQuery.isNotBlank()) search()
    }

    fun onQueryChange(query: String) = _state.update { it.copy(query = query) }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isEmpty()) return
        container.settings.rememberSearch(query)
        jobs.forEach { it.cancel() }
        jobs.clear()
        val sources = container.sources
        _state.update { state -> state.copy(results = sources.map { SourceResults(it.key, it.name) }) }
        val filters = BrowseFilters(container.settings.language.value, container.settings.showAdult.value)
        sources.forEach { source ->
            jobs +=
                viewModelScope.launch {
                    val result =
                        try {
                            val page = withContext(Dispatchers.IO) { source.browse(BrowseMode.SEARCH, query, 0, filters) }
                            SourceResults(source.key, source.name, loading = false, items = page.items)
                        } catch (e: IOException) {
                            Log.w(TAG, "Search failed on ${source.key}", e)
                            SourceResults(source.key, source.name, loading = false, error = e.message.orEmpty())
                        }
                    _state.update { state -> state.copy(results = state.results.map { if (it.key == source.key) result else it }) }
                }
        }
    }

    private companion object {
        const val TAG = "GlobalSearch"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    initialQuery: String,
    onBack: () -> Unit,
    onOpenManga: (source: String, id: String) -> Unit,
) {
    val viewModel = appViewModel(key = "global-search") { GlobalSearchViewModel(it, initialQuery) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.search_all_sources)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = screenContentPadding(padding, bottom = padding.calculateBottomPadding() + Dimens.SpaceXl),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            item {
                SearchField(
                    query = state.query,
                    onQueryChange = viewModel::onQueryChange,
                    placeholder = stringResource(R.string.search_all_sources),
                    onSearch = viewModel::search,
                )
            }
            items(state.results, key = { it.key }) { result -> SourceRow(result, onOpenManga) }
        }
    }
}

@Composable
private fun SourceRow(
    result: SourceResults,
    onOpenManga: (source: String, id: String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        val count = if (result.loading) "" else " · ${result.items.size}"
        Text(result.name + count, style = MaterialTheme.typography.titleSmall)
        when {
            result.loading -> Box(Modifier.fillMaxWidth().padding(Dimens.SpaceS)) { CenteredLoading() }
            result.error != null ->
                Text(
                    stringResource(R.string.error_source, result.name, result.error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            result.items.isEmpty() ->
                Text(
                    stringResource(R.string.browse_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            else ->
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
                    items(result.items, key = { it.id }) { manga ->
                        Box(Modifier.width(Dimens.RecentCoverWidth)) {
                            CoverTile(manga.coverUrl, manga.title, subtitle = null, onClick = { onOpenManga(result.key, manga.id) })
                        }
                    }
                }
        }
    }
}
