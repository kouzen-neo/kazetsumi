package com.kazetsumi.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.download.DownloadState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Waiting, running, and failed downloads by chapter URL; the latest attempt counts. */
@Composable
fun rememberActiveDownloads(): State<Map<String, DownloadState>> {
    val scheduler = appContainer().scheduler
    val flow =
        remember(scheduler) {
            scheduler
                .items()
                .map { items ->
                    items
                        .mapNotNull { item -> item.request?.let { it.url to item.state } }
                        .toMap()
                        .filterValues { it.active || it is DownloadState.Failed }
                }.distinctUntilChanged()
        }
    return flow.collectAsStateWithLifecycle(emptyMap())
}

/**
 * Returns a function that runs a download request and says how many chapters were queued. Asks for
 * the notification permission the first time (Android 13+); downloads run either way.
 */
@Composable
fun rememberDownloadStarter(): (queue: () -> Int) -> Unit {
    val context = LocalContext.current
    val resources = LocalResources.current
    val messages = LocalAppMessages.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return { queue ->
        val needsPermission =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        val queued = queue()
        messages.show(
            if (queued == 0) {
                resources.getString(R.string.nothing_to_download)
            } else {
                resources.getQuantityString(R.plurals.queued_toast, queued, queued)
            },
        )
    }
}
