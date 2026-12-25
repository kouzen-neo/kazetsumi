package com.kazetsumi.app.ui.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RemoveDone
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.kazetsumi.app.R
import com.kazetsumi.app.download.DownloadState
import com.kazetsumi.app.library.MangaChapter
import com.kazetsumi.app.share.ExportFormat
import com.kazetsumi.app.ui.components.ChapterDate
import com.kazetsumi.app.ui.components.DownloadStatusButton
import com.kazetsumi.app.ui.theme.Dimens

/** What a chapter row can do besides opening and selecting. */
class ChapterRowActions(
    val onToggleRead: () -> Unit,
    val onMarkPrevious: () -> Unit,
    val onDownload: () -> Unit,
    val onSave: (ExportFormat) -> Unit,
    val onSendPages: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * One chapter on the manga page: tap reads it, long press selects it, and the icon shows or
 * starts its download. Swiping right toggles read; swiping left deletes a download.
 */
@Composable
fun ChapterRow(
    chapter: MangaChapter,
    isRead: Boolean,
    download: DownloadState?,
    kazekoInstalled: Boolean,
    /** Null outside selection mode. */
    selected: Boolean?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    actions: ChapterRowActions,
) {
    val colors = MaterialTheme.colorScheme
    SwipeChapter(
        isRead = isRead,
        canToggleRead = selected == null,
        canDelete = selected == null && chapter.isDownloaded,
        onToggleRead = actions.onToggleRead,
        onDelete = actions.onDelete,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (selected == true) colors.surfaceContainerHighest else colors.background)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = stringResource(R.string.select_chapter),
                    onLongClick = onLongClick,
                    onClick = onClick,
                ).heightIn(min = Dimens.ChapterRowHeight)
                .padding(start = Dimens.ScreenMargin, end = Dimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).padding(vertical = Dimens.SpaceS),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
            ) {
                Text(
                    chapter.label.ifEmpty { chapter.url },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isRead) colors.onSurfaceVariant else colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val info = chapterInfo(chapter, isRead)
                if (info.isNotEmpty()) {
                    Text(
                        info,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (selected != null) {
                Icon(
                    if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    null,
                    Modifier.padding(Dimens.SpaceM).semantics { this.selected = selected },
                    tint = if (selected) colors.primary else colors.onSurfaceVariant,
                )
                return@Row
            }
            DownloadStatusButton(chapter.isDownloaded, download, actions.onDownload)
            ChapterMenu(chapter, isRead, kazekoInstalled, actions)
        }
    }
}

/** "Read · EN · Group · 24 pages · CBZ · 3 Dec 2026", leaving out what is unknown. */
@Composable
private fun chapterInfo(
    chapter: MangaChapter,
    isRead: Boolean,
): String {
    val pages = chapter.local?.pages ?: chapter.pages
    return listOf(
        if (isRead) stringResource(R.string.chapter_read_badge) else "",
        chapter.language.uppercase(),
        chapter.group,
        if (pages > 0) pluralStringResource(R.plurals.pages_label, pages, pages) else "",
        when {
            chapter.local?.isPdf == true -> stringResource(R.string.format_pdf)
            chapter.local?.isCbz == true -> stringResource(R.string.format_cbz)
            else -> ""
        },
        ChapterDate.format(if (chapter.publishedAt > 0) chapter.publishedAt else chapter.local?.downloadedAt ?: 0),
    ).filter { it.isNotEmpty() }.joinToString(" · ")
}

@Composable
private fun ChapterMenu(
    chapter: MangaChapter,
    isRead: Boolean,
    kazekoInstalled: Boolean,
    actions: ChapterRowActions,
) {
    var open by remember { mutableStateOf(false) }

    @Composable
    fun Item(
        icon: ImageVector,
        label: Int,
        onClick: () -> Unit,
    ) = DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, null) },
        onClick = {
            open = false
            onClick()
        },
    )
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.more_actions)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Item(
                if (isRead) Icons.Rounded.RemoveDone else Icons.Rounded.Done,
                if (isRead) R.string.mark_unread else R.string.mark_read,
                actions.onToggleRead,
            )
            Item(Icons.Rounded.DoneAll, R.string.mark_previous_read, actions.onMarkPrevious)
            if (!chapter.isDownloaded) return@DropdownMenu
            Item(Icons.Rounded.SaveAlt, R.string.save_as_pdf) { actions.onSave(ExportFormat.PDF) }
            Item(Icons.Rounded.SaveAlt, R.string.save_as_cbz) { actions.onSave(ExportFormat.CBZ) }
            if (kazekoInstalled) {
                Item(Icons.Rounded.Translate, R.string.send_to_kazeko_full, actions.onSendPages)
            } else {
                Item(Icons.Rounded.Share, R.string.share_pages, actions.onSendPages)
            }
            Item(Icons.Rounded.Delete, R.string.delete_download, actions.onDelete)
        }
    }
}

/** Swipe right toggles read, swipe left deletes the download (the caller shows Undo). */
@Composable
private fun SwipeChapter(
    isRead: Boolean,
    canToggleRead: Boolean,
    canDelete: Boolean,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state =
        rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> onToggleRead()
                    SwipeToDismissBoxValue.EndToStart -> onDelete()
                    SwipeToDismissBoxValue.Settled -> Unit
                }
                // Always spring back; the row stays in the list.
                false
            },
        )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = canToggleRead,
        enableDismissFromEndToStart = canDelete,
        backgroundContent = {
            val colors = MaterialTheme.colorScheme
            val (icon, alignment, tint) =
                when (state.dismissDirection) {
                    SwipeToDismissBoxValue.StartToEnd ->
                        Triple(if (isRead) Icons.Rounded.RemoveDone else Icons.Rounded.Done, Alignment.CenterStart, colors.onSurface)
                    SwipeToDismissBoxValue.EndToStart -> Triple(Icons.Rounded.Delete, Alignment.CenterEnd, colors.error)
                    SwipeToDismissBoxValue.Settled -> Triple(null, Alignment.Center, colors.onSurface)
                }
            Box(
                Modifier.fillMaxSize().background(colors.surfaceContainerHighest).padding(horizontal = Dimens.SpaceL),
                contentAlignment = alignment,
            ) {
                if (icon != null) Icon(icon, null, tint = tint)
            }
        },
    ) { content() }
}
