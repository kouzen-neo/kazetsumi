package com.kazetsumi.app.ui.browse

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.library.RecentManga
import com.kazetsumi.app.settings.Settings
import com.kazetsumi.app.ui.components.CoverTile
import com.kazetsumi.app.ui.components.ErrorBlock
import com.kazetsumi.app.ui.components.ScreenHeader
import com.kazetsumi.app.ui.components.SearchField
import com.kazetsumi.app.ui.components.SegmentedChoice
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.sources.SourcePackEmpty
import com.kazetsumi.app.ui.theme.Dimens
import com.kazetsumi.source.api.BrowseMode

private const val LOAD_MORE_THRESHOLD = 6
internal const val REPORT_BROKEN_SOURCE_URL =
    "https://github.com/Notko-dump/kazetsumi-sources/issues/new?template=broken_source.yml"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseScreen(
    onOpenManga: (source: String, id: String) -> Unit,
    onOpenBrowser: () -> Unit,
    onSearchAll: (query: String) -> Unit,
) {
    val viewModel = appViewModel { BrowseViewModel(it) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val container = appContainer()
    val sources = container.sources
    val sourceName = container.source(state.source)?.name.orEmpty()
    val pack by container.packs.pack.collectAsStateWithLifecycle()
    val libraryManga by container.library.manga.collectAsStateWithLifecycle()
    val recent by container.recent.items.collectAsStateWithLifecycle()
    val historyText by container.settings.searchHistory.flow
        .collectAsStateWithLifecycle()
    val history = Settings.splitLines(historyText)
    // Browse ids of manga already in the Library (bookmarked or with downloaded chapters).
    val inLibrary =
        remember(libraryManga, state.source) {
            libraryManga
                .filter { it.site == state.source && (it.bookmarked || it.chapters.isNotEmpty()) }
                .flatMap { listOf(it.sourceId, it.key) }
                .toSet()
        }
    val grid = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val last =
                grid.layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index ?: 0
            last >= grid.layoutInfo.totalItemsCount - LOAD_MORE_THRESHOLD
        }
    }
    LaunchedEffect(nearEnd, state.items.size) { if (nearEnd) viewModel.loadMore() }

    var showFilters by remember { mutableStateOf(false) }
    if (showFilters) {
        FilterSheet(
            options = state.filterOptions,
            error = state.filterError,
            genres = state.genres,
            status = state.status,
            onRetry = viewModel::loadFilters,
            onApply = { genres, status ->
                showFilters = false
                viewModel.applyFilters(genres, status)
            },
            onDismiss = { showFilters = false },
        )
    }
    Scaffold(
        topBar = {
            ScreenHeader(title = stringResource(R.string.tab_browse), subtitle = sourceName) {
                if (sources.size > 1) {
                    IconButton(onClick = { onSearchAll(state.query) }) {
                        Icon(Icons.Rounded.TravelExplore, stringResource(R.string.search_all_sources))
                    }
                }
                TextButton(onClick = onOpenBrowser) {
                    Icon(Icons.Rounded.Language, null, Modifier.size(Dimens.IconS))
                    Spacer(Modifier.width(Dimens.SpaceXs))
                    Text(stringResource(R.string.source_browser))
                }
            }
        },
    ) { padding ->
        if (pack == null) {
            SourcePackEmpty(Modifier.padding(padding))
            return@Scaffold
        }
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Adaptive(Dimens.CoverMinWidth),
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(padding, bottom = Dimens.NavBarClearance),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SegmentedChoice(sources.map { it.key to it.name }, state.source, viewModel::setSource)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                SearchField(
                    query = state.query,
                    onQueryChange = viewModel::onQueryChange,
                    placeholder = stringResource(R.string.search_source, sourceName),
                    onSearch = viewModel::search,
                )
            }
            if (state.mode != BrowseMode.SEARCH && history.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SearchHistory(history, onPick = viewModel::searchFor, onClear = { container.settings.searchHistory.set("") })
                }
            }
            if (state.mode != BrowseMode.SEARCH && recent.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    RecentRow(recent, onOpen = onOpenManga, onClear = container.recent::clear)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                    SegmentedChoice(
                        listOf(
                            BrowseMode.POPULAR to stringResource(R.string.mode_popular),
                            BrowseMode.LATEST to stringResource(R.string.mode_latest),
                        ),
                        state.mode,
                        viewModel::setMode,
                        Modifier.weight(1f),
                    )
                    FilterButton(state.filterCount) {
                        viewModel.loadFilters()
                        showFilters = true
                    }
                }
            }
            items(state.items, key = { it.id }) { manga ->
                val licensed = manga.id in state.licensed
                CoverTile(
                    manga.coverUrl,
                    manga.title,
                    subtitle = if (licensed) stringResource(R.string.licensed_badge) else null,
                    onClick = { onOpenManga(state.source, manga.id) },
                    dimmed = licensed,
                    badge =
                        if (manga.id in inLibrary || MangaRef.keyFor(state.source, manga.url) in inLibrary) {
                            stringResource(R.string.in_library_badge)
                        } else {
                            null
                        },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                val context = LocalContext.current
                when {
                    state.error != null ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ErrorBlock(stringResource(R.string.error_source, sourceName, state.error.orEmpty()), viewModel::retry)
                            TextButton(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, REPORT_BROKEN_SOURCE_URL.toUri()))
                                },
                            ) { Text(stringResource(R.string.report_broken_source)) }
                        }
                    state.loading ->
                        Box(Modifier.fillMaxWidth().padding(Dimens.SpaceL), contentAlignment = Alignment.Center) {
                            LoadingIndicator(Modifier.size(Dimens.LoadingIndicatorSize))
                        }
                    state.items.isEmpty() ->
                        Text(
                            stringResource(R.string.browse_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(Dimens.SpaceL),
                        )
                }
            }
        }
    }
}

/** Recent searches as chips; tapping one searches again. */
@Composable
private fun SearchHistory(
    history: List<String>,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.History, stringResource(R.string.search_history), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        history.forEach { query -> AssistChip(onClick = { onPick(query) }, label = { Text(query, maxLines = 1) }) }
        TextButton(onClick = onClear) { Text(stringResource(R.string.clear)) }
    }
}

/** Manga opened from Browse lately, newest first, from every source. */
@Composable
private fun RecentRow(
    recent: List<RecentManga>,
    onOpen: (source: String, id: String) -> Unit,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.recently_viewed), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onClear) { Text(stringResource(R.string.clear)) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            items(recent, key = { "${it.source}:${it.id}" }) { manga ->
                Box(Modifier.width(Dimens.RecentCoverWidth)) {
                    CoverTile(manga.coverUrl, manga.title, subtitle = null, onClick = { onOpen(manga.source, manga.id) })
                }
            }
        }
    }
}

/** Opens the filter sheet; shows how many filters are on. */
@Composable
private fun FilterButton(
    count: Int,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.filter_title)
    BadgedBox(badge = { if (count > 0) Badge { Text(count.toString()) } }) {
        FilledTonalIconButton(onClick = onClick) { Icon(Icons.Rounded.Tune, label) }
    }
}
