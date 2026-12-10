package com.kazetsumi.app.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.R
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.engine.SiteInfo
import com.kazetsumi.app.sites.SiteCatalog
import com.kazetsumi.app.ui.components.CenteredLoading
import com.kazetsumi.app.ui.components.ErrorBlock
import com.kazetsumi.app.ui.components.SearchField
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.errorText
import com.kazetsumi.app.ui.theme.Dimens
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SitesState(
    val loading: Boolean = true,
    val sites: List<SiteInfo> = emptyList(),
    val failure: EngineFailure? = null,
    val query: String = "",
    val mangaOnly: Boolean = true,
)

class SupportedSitesViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _state = MutableStateFlow(SitesState())
    val state: StateFlow<SitesState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, failure = null) }
        viewModelScope.launch {
            // Retry asks the engine again; the first open reuses what the browser already loaded.
            val failure = container.sites.load(force = _state.value.failure != null)
            _state.update { it.copy(loading = false, sites = container.sites.sites.value, failure = failure) }
        }
    }

    fun onQuery(query: String) = _state.update { it.copy(query = query) }

    fun setMangaOnly(value: Boolean) = _state.update { it.copy(mangaOnly = value) }

    fun visible(
        state: SitesState,
        showAdult: Boolean,
    ): List<SiteInfo> =
        state.sites.filter { site ->
            val isManga = SiteCatalog.isManga(site)
            val matches = state.query.isBlank() || site.name.contains(state.query, true) || site.url.contains(state.query, true)
            (!state.mangaOnly || isManga) && matches && (showAdult || !SiteCatalog.isAdult(site))
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportedSitesScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val viewModel = appViewModel { SupportedSitesViewModel(it) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val showAdult by appContainer()
        .settings.showAdult.flow
        .collectAsStateWithLifecycle()
    val visible = viewModel.visible(state, showAdult)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.supported_sites)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        if (state.loading) {
            CenteredLoading()
            return@Scaffold
        }
        LazyColumn(
            contentPadding = screenContentPadding(padding, bottom = padding.calculateBottomPadding() + Dimens.SpaceXl),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        ) {
            state.failure?.let { failure -> item { ErrorBlock(errorText(failure), viewModel::load) } }
            item {
                SearchField(
                    query = state.query,
                    onQueryChange = viewModel::onQuery,
                    placeholder = stringResource(R.string.sites_search),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                    FilterChip(state.mangaOnly, { viewModel.setMangaOnly(true) }, { Text(stringResource(R.string.sites_filter_manga)) })
                    FilterChip(!state.mangaOnly, { viewModel.setMangaOnly(false) }, { Text(stringResource(R.string.sites_filter_all)) })
                }
            }
            item {
                Text(
                    pluralStringResource(R.plurals.sites_count, visible.size, visible.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(visible, key = { it.name }) { site ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = site.url.isNotEmpty()) { onOpen(site.url) }
                        .padding(vertical = Dimens.SpaceXs),
                ) {
                    Text(site.name, style = MaterialTheme.typography.titleSmall)
                    if (site.url.isNotEmpty()) {
                        Text(site.url, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
