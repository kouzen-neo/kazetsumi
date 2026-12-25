package com.kazetsumi.app.ui.updates

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.download.DownloadRequest
import com.kazetsumi.app.download.DownloadState
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.library.UpdateFeed
import com.kazetsumi.app.library.UpdateItem
import com.kazetsumi.app.ui.components.ChapterDate
import com.kazetsumi.app.ui.components.Cover
import com.kazetsumi.app.ui.components.DownloadStatusButton
import com.kazetsumi.app.ui.components.EmptyState
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.rememberActiveDownloads
import com.kazetsumi.app.ui.components.rememberDownloadStarter
import com.kazetsumi.app.ui.components.rememberLibraryRefresh
import com.kazetsumi.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/** New chapters of bookmarked manga by the day a check found them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(
    onBack: () -> Unit,
    onOpenManga: (mangaKey: String) -> Unit,
    onReadChapter: (chapterUrl: String, label: String, mangaKey: String) -> Unit,
) {
    val container = appContainer()
    val library by container.library.manga.collectAsStateWithLifecycle()
    val readUrls by container.library.readUrls.collectAsStateWithLifecycle()
    val downloads by rememberActiveDownloads()
    val startDownload = rememberDownloadStarter()
    val refresh = rememberLibraryRefresh()
    val scope = rememberCoroutineScope()
    val updates = remember(library) { UpdateFeed.of(library) }
    val byDay = remember(updates) { updates.groupBy { ChapterDate.format(it.update.foundAt) } }
    val newest = updates.firstOrNull()?.update?.foundAt ?: 0L
    LaunchedEffect(newest) { if (newest > 0) container.settings.updatesSeenAt.set(newest.toString()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.updates_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
                actions = {
                    IconButton(onClick = refresh.start, enabled = !refresh.running) {
                        Icon(Icons.Rounded.Refresh, stringResource(R.string.updates_check))
                    }
                    if (updates.isNotEmpty()) {
                        IconButton(onClick = { scope.launch { container.library.clearUpdates() } }) {
                            Icon(Icons.Rounded.ClearAll, stringResource(R.string.updates_clear))
                        }
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refresh.running,
            onRefresh = refresh.start,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        ) {
            if (updates.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.NewReleases,
                    title = stringResource(R.string.updates_empty_title),
                    body = stringResource(R.string.updates_empty_body),
                    actionLabel = stringResource(R.string.updates_check).takeIf { !refresh.running },
                    onAction = refresh.start,
                )
                return@PullToRefreshBox
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + Dimens.SpaceXl),
            ) {
                byDay.forEach { (day, items) ->
                    item(key = day) {
                        Text(
                            day,
                            Modifier.padding(horizontal = Dimens.ScreenMargin, vertical = Dimens.SpaceS),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(items, key = { "${it.manga.key} ${it.update.url}" }) { item ->
                        UpdateRow(
                            item = item,
                            isRead = item.update.url in readUrls || item.update.url in item.manga.readChapters,
                            download = downloads[item.update.url],
                            onOpenManga = { onOpenManga(item.manga.key) },
                            onRead = { onReadChapter(item.update.url, item.update.label, item.manga.key) },
                            onDownload = {
                                startDownload {
                                    container.enqueue(listOf(requestFor(item)))
                                    1
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun requestFor(item: UpdateItem): DownloadRequest {
    val manga = item.manga
    val ref = MangaRef(manga.key, manga.title, manga.site, manga.url, manga.coverUrl)
    return DownloadRequest(item.update.url, item.update.label, ref, sourceId = manga.sourceId, language = item.update.language)
}

/** Tap the row to read, the cover to open the manga. */
@Composable
private fun UpdateRow(
    item: UpdateItem,
    isRead: Boolean,
    download: DownloadState?,
    onOpenManga: () -> Unit,
    onRead: () -> Unit,
    onDownload: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onRead)
            .padding(start = Dimens.ScreenMargin, end = Dimens.SpaceXs, top = Dimens.SpaceXs, bottom = Dimens.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        Cover(
            item.manga.coverUrl,
            Modifier
                .width(Dimens.TouchTarget)
                .clickable(onClickLabel = stringResource(R.string.open_manga), onClick = onOpenManga),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            Text(
                item.manga.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isRead) colors.onSurfaceVariant else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.update.label.ifEmpty { item.update.url },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DownloadStatusButton(item.local != null, download, onDownload)
    }
}
