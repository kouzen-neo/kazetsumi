package com.kazetsumi.app.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.download.DownloadItem
import com.kazetsumi.app.download.DownloadState
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.ui.components.Cover
import com.kazetsumi.app.ui.components.EmptyState
import com.kazetsumi.app.ui.components.ScreenHeader
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.errorText
import com.kazetsumi.app.ui.theme.Corners
import com.kazetsumi.app.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen() {
    val container = appContainer()
    val scheduler = container.scheduler
    val flow = remember { scheduler.items() }
    val items by flow.collectAsStateWithLifecycle(emptyList())
    Scaffold(
        topBar = {
            ScreenHeader(title = stringResource(R.string.tab_downloads)) {
                if (items.any { it.state is DownloadState.Paused }) {
                    IconButton(onClick = { container.resumeDownloads(items) }) {
                        Icon(Icons.Rounded.PlayArrow, stringResource(R.string.resume_all))
                    }
                }
                if (items.any { it.state.active }) {
                    IconButton(onClick = { scheduler.pauseAll(items) }) { Icon(Icons.Rounded.Pause, stringResource(R.string.pause_all)) }
                    IconButton(onClick = scheduler::cancelAll) { Icon(Icons.Rounded.StopCircle, stringResource(R.string.cancel_all)) }
                }
                if (items.any { !it.state.active }) {
                    IconButton(onClick = scheduler::clearFinished) { Icon(Icons.Rounded.ClearAll, stringResource(R.string.clear_finished)) }
                }
            }
        },
    ) { padding ->
        if (items.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Download,
                title = stringResource(R.string.downloads_empty_title),
                body = stringResource(R.string.downloads_empty_body),
                modifier = Modifier.padding(padding).padding(bottom = Dimens.NavBarClearance),
            )
            return@Scaffold
        }
        LazyColumn(
            contentPadding = screenContentPadding(padding, bottom = Dimens.NavBarClearance),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        ) {
            items(items, key = { it.id }) { item ->
                DownloadRow(
                    item = item,
                    onCancel = { scheduler.cancel(item.id) },
                    onRetry = item.request?.let { { container.retryDownload(item) } },
                    onStartNow =
                        if (item.state is DownloadState.Queued && item.request != null) {
                            { container.startDownloadNow(item) }
                        } else {
                            null
                        },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadRow(
    item: DownloadItem,
    onCancel: () -> Unit,
    onRetry: (() -> Unit)?,
    onStartNow: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val state = item.state
    // Older downloads only kept "Manga · Chapter" as one title.
    val series = item.series.ifBlank { item.title.substringBefore(" · ") }
    val chapter = item.chapter.ifBlank { item.title.substringAfter(" · ", "") }
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(Corners.Card))
            .padding(Dimens.SpaceM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        Cover(item.coverUrl.ifBlank { null }, Modifier.width(Dimens.DownloadCover))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            Text(series, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (chapter.isNotBlank()) {
                Text(
                    chapter,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state is DownloadState.Running && state.count > 0) {
                LinearWavyProgressIndicator(progress = { state.page.toFloat() / state.count }, modifier = Modifier.fillMaxWidth())
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                val color =
                    when (state) {
                        is DownloadState.Failed -> MaterialTheme.colorScheme.error
                        is DownloadState.Done -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                Icon(stateIcon(state), null, Modifier.size(Dimens.IconS), tint = color)
                Text(stateText(state), style = MaterialTheme.typography.labelMedium, color = color)
            }
        }
        if (onStartNow != null) {
            IconButton(onClick = onStartNow) { Icon(Icons.Rounded.KeyboardDoubleArrowUp, stringResource(R.string.start_now)) }
        }
        if (state.active) {
            IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) }
        } else if (state.retryable && onRetry != null) {
            IconButton(onClick = onRetry) { Icon(Icons.Rounded.Refresh, stringResource(R.string.retry)) }
        }
    }
}

private fun stateIcon(state: DownloadState): ImageVector =
    when (state) {
        DownloadState.Queued -> Icons.Rounded.Schedule
        is DownloadState.Running -> Icons.Rounded.Download
        is DownloadState.Done -> Icons.Rounded.CheckCircle
        is DownloadState.Failed -> Icons.Rounded.ErrorOutline
        DownloadState.Cancelled -> Icons.Rounded.Block
        DownloadState.Paused -> Icons.Rounded.Pause
    }

@Composable
private fun stateText(state: DownloadState): String =
    when (state) {
        DownloadState.Queued -> stringResource(R.string.state_queued)
        is DownloadState.Running ->
            if (state.count >
                0
            ) {
                stringResource(R.string.state_running, state.page, state.count)
            } else {
                stringResource(R.string.state_starting)
            }
        is DownloadState.Done -> pluralStringResource(R.plurals.state_done, state.pages, state.pages)
        is DownloadState.Failed -> errorText(EngineFailure(state.kind, state.message))
        DownloadState.Cancelled -> stringResource(R.string.state_cancelled)
        DownloadState.Paused -> stringResource(R.string.state_paused)
    }
