package com.kazetsumi.app.ui.browse

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.library.RecentManga
import com.kazetsumi.app.ui.components.CenteredLoading
import com.kazetsumi.app.ui.components.ChapterDate
import com.kazetsumi.app.ui.components.ChapterSelectRow
import com.kazetsumi.app.ui.components.Cover
import com.kazetsumi.app.ui.components.DownloadSelectionButton
import com.kazetsumi.app.ui.components.ErrorBlock
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.SelectionHeader
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.components.chapterLabeler
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.theme.Dimens
import com.kazetsumi.source.api.MangaDetails
import kotlinx.coroutines.launch

private const val COLLAPSED_DESCRIPTION_LINES = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaDetailScreen(
    source: String,
    id: String,
    onBack: () -> Unit,
    onOpenBrowser: (String) -> Unit,
    onReadChapter: (chapterUrl: String, label: String, mangaKey: String) -> Unit,
) {
    val container = appContainer()
    val viewModel = appViewModel(key = "$source-$id") { MangaDetailViewModel(it, source, id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val libraryManga by container.library.manga.collectAsStateWithLifecycle()
    val readUrls by container.library.readUrls.collectAsStateWithLifecycle()
    val sourceName = container.source(source)?.name ?: source
    val label = chapterLabeler()
    val scope = rememberCoroutineScope()
    val messages = LocalAppMessages.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    var pickSite by remember { mutableStateOf(false) }
    val title = state.details?.summary?.title
    val mangaKey =
        state.details
            ?.summary
            ?.let { MangaRef.keyFor(source, it.url) }
            .orEmpty()
    val bookmarked = libraryManga.any { it.key == mangaKey && it.bookmarked }
    LaunchedEffect(mangaKey) {
        if (mangaKey.isNotEmpty()) container.library.clearNewChapters(mangaKey)
        state.details?.summary?.let { container.recent.add(RecentManga(source, id, it.title, it.coverUrl)) }
    }
    if (pickSite && title != null) {
        OtherSitePicker(
            title = title,
            onPick = { url ->
                pickSite = false
                onOpenBrowser(url)
            },
            onDismiss = { pickSite = false },
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.details
                            ?.summary
                            ?.title
                            .orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
                actions = {
                    if (state.chapters.isNotEmpty() && !state.loading) {
                        DownloadNextMenu { count ->
                            val added = viewModel.downloadNextUnread(count, readUrls) { label(it.volume, it.number, it.title) }
                            messages.show(
                                if (added == 0) {
                                    resources.getString(R.string.download_next_none)
                                } else {
                                    resources.getQuantityString(R.plurals.queued_toast, added, added)
                                },
                            )
                        }
                    }
                    if (state.details != null) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                scope.launch {
                                    val saved = viewModel.toggleBookmark() ?: return@launch
                                    messages.show(
                                        resources.getString(if (saved) R.string.bookmark_added else R.string.bookmark_removed),
                                    )
                                }
                            },
                        ) {
                            Icon(
                                if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                stringResource(if (bookmarked) R.string.bookmark_remove else R.string.bookmark_add),
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            DownloadSelectionButton(state.selected.size) { viewModel.download { label(it.volume, it.number, it.title) } }
        },
    ) { padding ->
        val details = state.details
        if (details == null) {
            if (state.error != null) {
                ErrorBlock(stringResource(R.string.error_source, sourceName, state.error.orEmpty()), viewModel::load, Modifier)
            } else {
                CenteredLoading()
            }
            return@Scaffold
        }
        LazyColumn(
            contentPadding = screenContentPadding(padding, bottom = padding.calculateBottomPadding() + Dimens.NavBarClearance),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        ) {
            item { Header(details) }
            if (state.chapters.isNotEmpty() && !state.loading) {
                item {
                    val missing = missingChapters(state, details.lastChapter)
                    OtherSites(
                        note =
                            when {
                                missing == null -> null
                                missing.isEmpty() -> stringResource(R.string.chapters_partly_licensed)
                                else -> stringResource(R.string.chapters_incomplete, newestChapter(state), missing)
                            },
                        onSearch = { pickSite = true },
                    )
                }
            }
            if (state.chapters.isNotEmpty()) {
                item {
                    val language = state.language.ifEmpty { stringResource(R.string.language_all) }
                    val source =
                        if (state.fromPublisher) {
                            stringResource(
                                R.string.from_publisher,
                            )
                        } else {
                            stringResource(R.string.language_label, language)
                        }
                    SelectionHeader(
                        title = "$source · ${state.chapters.size}",
                        allSelected = state.chapters.isNotEmpty() && state.selected.size == state.chapters.size,
                        onSelectAll = viewModel::selectAll,
                    )
                }
            }
            when {
                state.loading -> item { CenteredLoading() }
                state.error != null ->
                    item {
                        ErrorBlock(
                            stringResource(R.string.error_source, sourceName, state.error.orEmpty()),
                            viewModel::load,
                        )
                    }
                state.chapters.isEmpty() ->
                    item {
                        NoHostedChapters(state.publisher, state.external.isNotEmpty()) { pickSite = true }
                    }
            }
            items(state.chapters, key = { it.url }) { chapter ->
                val chapterTitle = label(chapter.volume, chapter.number, chapter.title)
                val date = ChapterDate.format(chapter.publishedAt)
                val details =
                    listOf(
                        chapter.language.uppercase(),
                        chapter.group,
                        if (chapter.pages > 0) {
                            pluralStringResource(R.plurals.pages_label, chapter.pages, chapter.pages)
                        } else {
                            ""
                        },
                        date,
                    ).filter { it.isNotEmpty() }
                        .joinToString(" · ")
                ChapterSelectRow(
                    label = chapterTitle,
                    details = details,
                    selected = chapter.url in state.selected,
                    read = chapter.url in readUrls,
                    onRead = { onReadChapter(chapter.url, chapterTitle, mangaKey) },
                    onToggle = { viewModel.toggle(chapter.url) },
                )
            }
        }
    }
}

/** How many chapters each Download next choice queues; [Int.MAX_VALUE] means every unread chapter. */
private val NEXT_UNREAD_CHOICES = listOf(NEXT_UNREAD_FEW, NEXT_UNREAD_MANY, Int.MAX_VALUE)
private const val NEXT_UNREAD_FEW = 5
private const val NEXT_UNREAD_MANY = 10

/** Toolbar menu that queues the next unread chapters. */
@Composable
private fun DownloadNextMenu(onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.DownloadForOffline, stringResource(R.string.download_next)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            NEXT_UNREAD_CHOICES.forEach { count ->
                DropdownMenuItem(
                    text = {
                        Text(
                            if (count == Int.MAX_VALUE) {
                                stringResource(R.string.download_next_all)
                            } else {
                                pluralStringResource(R.plurals.download_next_count, count, count)
                            },
                        )
                    },
                    onClick = {
                        open = false
                        onPick(count)
                    },
                )
            }
        }
    }
}

/** Lets the user pick which gallery-dl-supported site to search for [title]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OtherSitePicker(
    title: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val pack by appContainer().packs.pack.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.search_other_sites_for, title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = Dimens.ScreenMargin, vertical = Dimens.SpaceS),
        )
        LazyColumn(contentPadding = PaddingValues(bottom = Dimens.SpaceXl)) {
            items(pack?.searchSites.orEmpty(), key = { it.host }) { site ->
                ListItem(
                    headlineContent = { Text(site.name) },
                    supportingContent = { Text(site.host) },
                    leadingContent = { Icon(Icons.Rounded.Public, contentDescription = null) },
                    modifier = Modifier.clickable { onPick(site.searchUrl(title)) },
                )
            }
        }
    }
}

/**
 * The final chapter number when the list looks incomplete (newest listed chapter below the
 * series' last one), "" when it is incomplete for an unknown amount (some chapters only link to
 * a publisher), null when it looks complete.
 */
private fun missingChapters(
    state: MangaDetailState,
    lastChapter: String,
): String? {
    if (state.fromPublisher) return null
    val last = lastChapter.toDoubleOrNull()
    val newest = state.chapters.mapNotNull { it.number.toDoubleOrNull() }.maxOrNull() ?: 0.0
    return when {
        last != null && newest < last -> lastChapter
        state.external.isNotEmpty() -> ""
        else -> null
    }
}

/** Highest chapter number MangaDex lists, as text ("0" when none is numbered). */
private fun newestChapter(state: MangaDetailState): String =
    state.chapters
        .maxByOrNull { it.number.toDoubleOrNull() ?: -1.0 }
        ?.number
        ?.ifEmpty { "0" } ?: "0"

/** Link to the other-site search, with a note when MangaDex is missing chapters. */
@Composable
private fun OtherSites(
    note: String?,
    onSearch: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
        if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val content: @Composable () -> Unit = {
            Icon(Icons.Rounded.TravelExplore, contentDescription = null)
            Spacer(Modifier.width(Dimens.SpaceS))
            Text(stringResource(R.string.search_other_sites))
        }
        if (note != null) {
            FilledTonalButton(onClick = onSearch) { content() }
        } else {
            TextButton(onClick = onSearch) { content() }
        }
    }
}

/** Explains why nothing can be downloaded here and offers the other-site search. */
@Composable
private fun NoHostedChapters(
    publisher: PublisherSupport,
    licensed: Boolean,
    onSearchOtherSites: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        val message =
            when {
                publisher == PublisherSupport.CHECKING -> R.string.publisher_checking
                licensed -> R.string.no_chapters_licensed
                else -> R.string.no_chapters
            }
        Text(stringResource(message), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (publisher == PublisherSupport.CHECKING) {
            CenteredLoading()
        } else {
            FilledTonalButton(onClick = onSearchOtherSites) {
                Icon(Icons.Rounded.TravelExplore, contentDescription = null)
                Spacer(Modifier.width(Dimens.SpaceS))
                Text(stringResource(R.string.search_other_sites))
            }
        }
    }
}

@Composable
private fun Header(details: MangaDetails) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceL)) {
            Cover(details.summary.coverUrl, Modifier.width(Dimens.DetailCoverWidth))
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Text(details.summary.title, style = MaterialTheme.typography.headlineSmall)
                if (details.authors.isNotEmpty()) {
                    Text(stringResource(R.string.by_authors, details.authors.joinToString()), style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    listOfNotNull(details.status.replaceFirstChar { it.uppercase() }, details.year?.toString()).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (details.description.isNotEmpty()) {
            val linkColor = MaterialTheme.colorScheme.primary
            val description =
                remember(details.description, linkColor) { MangaDexMarkdown.render(details.description, SpanStyle(color = linkColor)) }
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_DESCRIPTION_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.animateContentSize(),
            )
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.show_less else R.string.show_more))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            details.tags.forEach { AssistChip(onClick = {}, label = { Text(it) }) }
        }
    }
}
