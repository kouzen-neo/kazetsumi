package com.kazetsumi.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.kazetsumi.app.R
import com.kazetsumi.app.download.DownloadState
import com.kazetsumi.app.ui.theme.Dimens

/** Shows whether a chapter is downloaded, waiting, or downloading; otherwise a button that downloads it. */
@Composable
fun DownloadStatusButton(
    downloaded: Boolean,
    download: DownloadState?,
    onDownload: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when {
        downloaded ->
            Status { Icon(Icons.Rounded.DownloadDone, stringResource(R.string.state_downloaded), tint = muted) }
        download is DownloadState.Queued ->
            Status { Icon(Icons.Rounded.Schedule, stringResource(R.string.state_queued), tint = muted) }
        download is DownloadState.Running -> {
            val label = stringResource(R.string.state_running, download.page, download.count)
            val modifier = Modifier.size(Dimens.NavIconSize).semantics { contentDescription = label }
            Status {
                if (download.count > 0) {
                    CircularProgressIndicator(
                        progress = { download.page.toFloat() / download.count },
                        modifier = modifier,
                        strokeWidth = Dimens.SmallProgressStroke,
                    )
                } else {
                    CircularProgressIndicator(modifier, strokeWidth = Dimens.SmallProgressStroke)
                }
            }
        }
        download is DownloadState.Failed ->
            IconButton(onClick = onDownload) {
                Icon(Icons.Rounded.Error, stringResource(R.string.download_again), tint = MaterialTheme.colorScheme.error)
            }
        else ->
            IconButton(onClick = onDownload) { Icon(Icons.Rounded.Download, stringResource(R.string.download_chapter), tint = muted) }
    }
}

@Composable
private fun Status(content: @Composable () -> Unit) {
    Box(Modifier.size(Dimens.TouchTarget), contentAlignment = Alignment.Center) { content() }
}
