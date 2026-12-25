package com.kazetsumi.app.ui.more

import android.text.format.Formatter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.StorageUsage
import com.kazetsumi.app.ui.components.SettingsGroup
import com.kazetsumi.app.ui.components.SettingsRow
import com.kazetsumi.app.ui.components.appContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Totals over the Library: titles, chapters, pages, reading, and storage. */
@Composable
internal fun StatisticsSection() {
    val container = appContainer()
    val context = LocalContext.current
    val manga by container.library.manga.collectAsStateWithLifecycle()
    val readUrls by container.library.readUrls.collectAsStateWithLifecycle()
    val chapters = manga.flatMap { it.chapters }
    val size by produceState(0L, chapters) {
        value = withContext(Dispatchers.IO) { StorageUsage.bytes(chapters) }
    }
    val rows =
        listOf(
            Triple(Icons.Rounded.CollectionsBookmark, R.string.stats_manga, manga.size.toString()),
            Triple(Icons.Rounded.Download, R.string.stats_downloaded, chapters.size.toString()),
            Triple(Icons.Rounded.Image, R.string.stats_pages, chapters.sumOf { it.pages }.toString()),
            Triple(Icons.Rounded.Done, R.string.stats_read, readUrls.size.toString()),
            Triple(Icons.Rounded.Storage, R.string.stats_storage, Formatter.formatShortFileSize(context, size)),
        )
    SettingsGroup(
        null,
        rows.map { (icon, title, value) ->
            val row: @Composable () -> Unit = {
                SettingsRow(icon, stringResource(title)) {
                    Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            row
        },
    )
}
