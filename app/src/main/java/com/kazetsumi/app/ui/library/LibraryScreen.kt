package com.kazetsumi.app.ui.library

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.CbzPages
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.LibraryManga
import com.kazetsumi.app.library.LibraryUpdates
import com.kazetsumi.app.library.PdfPages
import com.kazetsumi.app.settings.Settings
import com.kazetsumi.app.ui.components.Cover
import com.kazetsumi.app.ui.components.CoverTile
import com.kazetsumi.app.ui.components.EmptyState
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.ScreenHeader
import com.kazetsumi.app.ui.components.SearchField
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.theme.Corners
import com.kazetsumi.app.ui.theme.Dimens
import kotlinx.coroutines.launch
import java.io.File

private enum class LibraryFilter { ALL, BOOKMARKED, DOWNLOADED, UNREAD, CATEGORY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpen: (String) -> Unit,
    onBrowse: () -> Unit,
) {
    val container = appContainer()
    val manga by container.library.manga.collectAsStateWithLifecycle()
    val readUrls by container.library.readUrls.collectAsStateWithLifecycle()
    val sort by container.settings.librarySort.flow
        .collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val messages = LocalAppMessages.current
    val scope = rememberCoroutineScope()

    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    // The category shown while [filter] is CATEGORY.
    var category by remember { mutableStateOf("") }
    val layout by container.settings.libraryLayout.flow
        .collectAsStateWithLifecycle()
    val listLayout = layout == Settings.LAYOUT_LIST
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    fun hasUnread(item: LibraryManga): Boolean =
        item.newChaptersCount > 0 || item.chapters.any { it.url !in readUrls && it.url !in item.readChapters }

    val filtered =
        remember(manga, filter, category, query, sort, readUrls) {
            val trimmed = query.trim().lowercase()
            val byFilter =
                when (filter) {
                    LibraryFilter.ALL -> manga
                    LibraryFilter.BOOKMARKED -> manga.filter { it.bookmarked }
                    LibraryFilter.DOWNLOADED -> manga.filter { it.chapters.isNotEmpty() }
                    LibraryFilter.UNREAD -> manga.filter(::hasUnread)
                    LibraryFilter.CATEGORY -> manga.filter { it.category == category }
                }
            val bySearch =
                if (trimmed.isEmpty()) {
                    byFilter
                } else {
                    byFilter.filter { it.title.lowercase().contains(trimmed) || it.site.lowercase().contains(trimmed) }
                }
            when (sort) {
                Settings.SORT_TITLE -> bySearch.sortedBy { it.title.lowercase() }
                Settings.SORT_UNREAD ->
                    bySearch.sortedWith(
                        compareByDescending<LibraryManga> { hasUnread(it) }.thenByDescending { it.updatedAt },
                    )
                else -> bySearch.sortedByDescending { it.updatedAt }
            }
        }

    Scaffold(
        topBar = {
            ScreenHeader(
                title = stringResource(R.string.tab_library),
                subtitle = if (manga.isEmpty()) null else pluralStringResource(R.plurals.title_count, manga.size, manga.size),
            ) {
                if (manga.isNotEmpty()) {
                    IconButton(onClick = {
                        searching = !searching
                        if (!searching) query = ""
                    }) {
                        Icon(
                            if (searching) Icons.Rounded.Close else Icons.Rounded.Search,
                            stringResource(if (searching) R.string.clear_search else R.string.library_search),
                        )
                    }
                    IconButton(onClick = {
                        container.settings.libraryLayout.set(if (listLayout) Settings.LAYOUT_GRID else Settings.LAYOUT_LIST)
                    }) {
                        Icon(
                            if (listLayout) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                            stringResource(if (listLayout) R.string.layout_grid else R.string.layout_list),
                        )
                    }
                    Box {
                        IconButton(onClick = { sortMenuOpen = true }) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.library_sort))
                        }
                        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                            listOf(
                                Settings.SORT_RECENT to R.string.sort_recent,
                                Settings.SORT_TITLE to R.string.sort_title,
                                Settings.SORT_UNREAD to R.string.sort_unread,
                            ).forEach { (value, labelRes) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(labelRes)) },
                                    onClick = {
                                        sortMenuOpen = false
                                        container.settings.librarySort.set(value)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        if (manga.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.CollectionsBookmark,
                title = stringResource(R.string.library_empty_title),
                body = stringResource(R.string.library_empty_body),
                actionLabel = stringResource(R.string.library_empty_action),
                onAction = onBrowse,
                modifier = Modifier.padding(padding).padding(bottom = Dimens.NavBarClearance),
            )
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            if (searching) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.library_search),
                    onSearch = {},
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenMargin, vertical = Dimens.SpaceXs),
                )
            }
            // Each option: filter, category value ("" unless CATEGORY), label.
            val filterOptions =
                buildList {
                    add(Triple(LibraryFilter.ALL, "", stringResource(R.string.library_filter_all)))
                    if (manga.any { it.bookmarked }) {
                        add(Triple(LibraryFilter.BOOKMARKED, "", stringResource(R.string.library_filter_bookmarked)))
                    }
                    if (manga.any { it.chapters.isNotEmpty() }) {
                        add(Triple(LibraryFilter.DOWNLOADED, "", stringResource(R.string.library_filter_downloaded)))
                    }
                    if (manga.any(::hasUnread)) add(Triple(LibraryFilter.UNREAD, "", stringResource(R.string.library_filter_unread)))
                    val used = manga.map { it.category }.filter { it.isNotEmpty() }.toSet()
                    val ordered = BUILT_IN_CATEGORIES.map { it.first } + container.settings.categoryList
                    (ordered.filter { it in used } + (used - ordered.toSet()).sorted()).forEach {
                        add(Triple(LibraryFilter.CATEGORY, it, categoryLabel(it)))
                    }
                }
            if (filterOptions.size > 1) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = Dimens.ScreenMargin, vertical = Dimens.SpaceXs),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                ) {
                    filterOptions.forEach { (option, value, label) ->
                        FilterChip(
                            selected = filter == option && category == value,
                            onClick = {
                                filter = option
                                category = value
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    if (refreshing) return@PullToRefreshBox
                    refreshing = true
                    scope.launch {
                        val found = LibraryUpdates.refreshAll(container)
                        refreshing = false
                        messages.show(
                            if (found > 0) {
                                resources.getQuantityString(R.plurals.updates_found, found, found)
                            } else {
                                resources.getString(R.string.updates_none)
                            },
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyVerticalGrid(
                    columns = if (listLayout) GridCells.Fixed(1) else GridCells.Adaptive(Dimens.CoverMinWidth),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = screenContentPadding(PaddingValues(), bottom = Dimens.NavBarClearance, extraTop = Dimens.SpaceS),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
                    verticalArrangement = Arrangement.spacedBy(if (listLayout) Dimens.SpaceS else Dimens.SpaceL),
                ) {
                    items(filtered, key = { it.key }) { item ->
                        val parts =
                            buildList {
                                if (item.newChaptersCount > 0) {
                                    add(stringResource(R.string.new_chapters_badge, item.newChaptersCount))
                                }
                                if (item.chapters.isNotEmpty()) {
                                    add(pluralStringResource(R.plurals.chapter_count, item.chapters.size, item.chapters.size))
                                } else if (item.bookmarked) {
                                    add(stringResource(R.string.bookmarked_label))
                                }
                            }
                        val cover = item.coverUrl ?: item.chapters.firstOrNull()?.let { chapterThumbnail(context, it) }
                        val subtitle = parts.joinToString(" · ").ifEmpty { null }
                        if (listLayout) {
                            LibraryRow(cover, item.title, subtitle, onClick = { onOpen(item.key) })
                        } else {
                            CoverTile(cover = cover, title = item.title, subtitle = subtitle, onClick = { onOpen(item.key) })
                        }
                    }
                }
            }
        }
    }
}

/** One Library entry as a list row: small cover, title, and chapter info. */
@Composable
private fun LibraryRow(
    cover: Any?,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Corners.Card))
            .clickable(onClick = onClick)
            .padding(Dimens.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        Cover(cover, Modifier.width(Dimens.ListCoverWidth))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Thumbnail for a downloaded chapter: first image file, page 0 of its PDF, or first image of its CBZ. */
internal fun chapterThumbnail(
    context: Context,
    chapter: LibraryChapter,
): File? =
    when {
        chapter.isPdf -> PdfPages.thumbnail(context, chapter.pdfPath)
        chapter.isCbz -> CbzPages.thumbnail(context, chapter.cbzPath)
        else -> ChapterFiles.pages(chapter.directory).firstOrNull()
    }
