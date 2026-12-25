package com.kazetsumi.app.ui.manga

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.kazetsumi.app.R
import com.kazetsumi.app.share.ExportFormat

/** Title bar actions of the manga page; a null action is not offered. */
class MangaTopBarActions(
    val onBack: () -> Unit,
    val onDownloadNext: ((Int) -> Unit)?,
    val onBookmark: (() -> Unit)?,
    val onSelect: (() -> Unit)?,
    val onCategory: (() -> Unit)?,
    val onSearchOtherSites: (() -> Unit)?,
    val onDelete: (() -> Unit)?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaTopBar(
    title: String,
    bookmarked: Boolean,
    actions: MangaTopBarActions,
) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = actions.onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
        },
        actions = {
            actions.onDownloadNext?.let { DownloadNextMenu(it) }
            actions.onBookmark?.let { onBookmark ->
                IconButton(onClick = onBookmark) {
                    Icon(
                        if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        stringResource(if (bookmarked) R.string.bookmark_remove else R.string.bookmark_add),
                    )
                }
            }
            val entries =
                listOfNotNull(
                    actions.onSelect?.let { MenuEntry(Icons.Rounded.Checklist, R.string.select_chapters, it) },
                    actions.onCategory?.let { MenuEntry(Icons.AutoMirrored.Rounded.LibraryBooks, R.string.category_title, it) },
                    actions.onSearchOtherSites?.let { MenuEntry(Icons.Rounded.TravelExplore, R.string.search_other_sites, it) },
                    actions.onDelete?.let { MenuEntry(Icons.Rounded.Delete, R.string.delete_manga, it) },
                )
            if (entries.isNotEmpty()) EntryMenu(entries)
        },
    )
}

/** Actions on the picked chapters; a null action does not apply to them. */
class SelectionActions(
    val onClose: () -> Unit,
    val onSelectAll: () -> Unit,
    val onDownload: (() -> Unit)?,
    val onDelete: (() -> Unit)?,
    val onMarkRead: () -> Unit,
    val onSave: ((ExportFormat) -> Unit)?,
    val onSaveMerged: ((ExportFormat) -> Unit)?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    count: Int,
    actions: SelectionActions,
) {
    TopAppBar(
        title = { Text(pluralStringResource(R.plurals.selected_count, count, count)) },
        navigationIcon = {
            IconButton(onClick = actions.onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) }
        },
        actions = {
            IconButton(onClick = actions.onSelectAll) { Icon(Icons.Rounded.SelectAll, stringResource(R.string.select_all)) }
            actions.onDownload?.let {
                IconButton(onClick = it) { Icon(Icons.Rounded.Download, stringResource(R.string.download_chapter)) }
            }
            actions.onDelete?.let {
                IconButton(onClick = it) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete_download)) }
            }
            if (count == 0) return@TopAppBar
            EntryMenu(
                listOfNotNull(
                    MenuEntry(Icons.Rounded.DoneAll, R.string.mark_read, actions.onMarkRead),
                    actions.onSave?.let { save -> MenuEntry(Icons.Rounded.SaveAlt, R.string.save_as_pdf) { save(ExportFormat.PDF) } },
                    actions.onSave?.let { save -> MenuEntry(Icons.Rounded.SaveAlt, R.string.save_as_cbz) { save(ExportFormat.CBZ) } },
                    actions.onSaveMerged?.let { save ->
                        MenuEntry(Icons.AutoMirrored.Rounded.LibraryBooks, R.string.merge_as_pdf) { save(ExportFormat.PDF) }
                    },
                    actions.onSaveMerged?.let { save ->
                        MenuEntry(Icons.AutoMirrored.Rounded.LibraryBooks, R.string.merge_as_cbz) { save(ExportFormat.CBZ) }
                    },
                ),
            )
        },
    )
}

/** Which chapters the list shows, and in which order. */
data class ChapterView(
    val oldestFirst: Boolean,
    val hideRead: Boolean,
    val downloadedOnly: Boolean,
)

/** Menu beside the chapter count for order and filters. */
@Composable
fun ChapterViewMenu(
    view: ChapterView,
    onChange: (ChapterView) -> Unit,
) = IconMenu(Icons.Rounded.FilterList, R.string.chapter_view) {
    CheckItem(R.string.chapters_oldest_first, view.oldestFirst) { onChange(view.copy(oldestFirst = it)) }
    CheckItem(R.string.chapters_hide_read, view.hideRead) { onChange(view.copy(hideRead = it)) }
    CheckItem(R.string.chapters_downloaded_only, view.downloadedOnly) { onChange(view.copy(downloadedOnly = it)) }
}

@Composable
private fun CheckItem(
    label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) = DropdownMenuItem(
    text = { Text(stringResource(label)) },
    trailingIcon = { Checkbox(checked = checked, onCheckedChange = null) },
    onClick = { onChange(!checked) },
)

/** How many chapters each Download next choice queues; [Int.MAX_VALUE] means every unread chapter. */
private val NEXT_UNREAD_CHOICES = listOf(NEXT_UNREAD_FEW, NEXT_UNREAD_MANY, Int.MAX_VALUE)
private const val NEXT_UNREAD_FEW = 5
private const val NEXT_UNREAD_MANY = 10

/** Queues the next unread chapters. */
@Composable
private fun DownloadNextMenu(onPick: (Int) -> Unit) =
    IconMenu(Icons.Rounded.DownloadForOffline, R.string.download_next) { close ->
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
                    close()
                    onPick(count)
                },
            )
        }
    }

private class MenuEntry(
    val icon: ImageVector,
    val label: Int,
    val onClick: () -> Unit,
)

/** The three-dot menu. */
@Composable
private fun EntryMenu(entries: List<MenuEntry>) =
    IconMenu(Icons.Rounded.MoreVert, R.string.more_actions) { close ->
        entries.forEach { entry ->
            DropdownMenuItem(
                text = { Text(stringResource(entry.label)) },
                leadingIcon = { Icon(entry.icon, null) },
                onClick = {
                    close()
                    entry.onClick()
                },
            )
        }
    }

@Composable
private fun IconMenu(
    icon: ImageVector,
    label: Int,
    items: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(icon, stringResource(label)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { items { open = false } }
    }
}
