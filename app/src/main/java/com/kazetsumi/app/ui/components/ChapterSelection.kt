package com.kazetsumi.app.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.theme.Dimens

/** One selectable chapter line, with an optional Read button and read-state dimming. */
@Composable
fun ChapterSelectRow(
    label: String,
    details: String,
    selected: Boolean,
    read: Boolean = false,
    onRead: (() -> Unit)? = null,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = Dimens.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = selected, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(
                label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onRead != null) {
            IconButton(onClick = onRead) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, stringResource(R.string.read_chapter))
            }
        }
    }
}

/** Title line with a select all / none toggle. */
@Composable
fun SelectionHeader(
    title: String,
    allSelected: Boolean,
    onSelectAll: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = { onSelectAll(!allSelected) }) {
            Text(stringResource(if (allSelected) R.string.select_none else R.string.select_all))
        }
    }
}

/**
 * Download button for the selection. Asks for the notification permission the first time
 * (Android 13+); downloads run either way.
 */
@Composable
fun DownloadSelectionButton(
    count: Int,
    onDownload: () -> Int,
) {
    if (count == 0) return
    val context = LocalContext.current
    val resources = LocalResources.current
    val messages = LocalAppMessages.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    ExtendedFloatingActionButton(
        onClick = {
            val needsPermission =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            val queued = onDownload()
            messages.show(resources.getQuantityString(R.plurals.queued_toast, queued, queued))
        },
        icon = { Icon(Icons.Rounded.Download, null) },
        text = { Text(stringResource(R.string.download_selected, count)) },
        modifier = Modifier.navigationBarsPadding(),
    )
}

/** "Vol. 3 · Chapter 12: Title" from the parts a site provides. */
@Composable
fun chapterLabeler(): (volume: String, number: String, title: String) -> String {
    val chapterTemplate = stringResource(R.string.chapter_label)
    val volumeTemplate = stringResource(R.string.volume_label)
    return { volume, number, title -> chapterLabel(volumeTemplate, chapterTemplate, volume, number, title) }
}

/** [chapterLabeler] outside Compose, for background work. */
fun chapterLabeler(context: Context): (volume: String, number: String, title: String) -> String {
    val chapterTemplate = context.getString(R.string.chapter_label)
    val volumeTemplate = context.getString(R.string.volume_label)
    return { volume, number, title -> chapterLabel(volumeTemplate, chapterTemplate, volume, number, title) }
}

private fun chapterLabel(
    volumeTemplate: String,
    chapterTemplate: String,
    volume: String,
    number: String,
    title: String,
): String {
    val head =
        listOfNotNull(
            volume.takeIf { it.isNotEmpty() }?.let { volumeTemplate.format(it) },
            number.takeIf { it.isNotEmpty() }?.let { chapterTemplate.format(it) },
        ).joinToString(" · ")
    return listOf(head, title).filter { it.isNotEmpty() }.joinToString(": ")
}
