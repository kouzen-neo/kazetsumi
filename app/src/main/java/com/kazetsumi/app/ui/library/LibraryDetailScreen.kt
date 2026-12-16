package com.kazetsumi.app.ui.library

import android.content.Intent
import android.text.format.Formatter
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RemoveDone
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.ContinueTarget
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.LibraryManga
import com.kazetsumi.app.library.LibraryStore
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.library.PdfQuality
import com.kazetsumi.app.library.ReadingProgress
import com.kazetsumi.app.library.StorageUsage
import com.kazetsumi.app.settings.Settings
import com.kazetsumi.app.share.ShareActions
import com.kazetsumi.app.ui.components.ChapterDate
import com.kazetsumi.app.ui.components.Cover
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.theme.Corners
import com.kazetsumi.app.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryDetailScreen(
    key: String,
    onBack: () -> Unit,
    onRead: (chapter: LibraryChapter, mangaKey: String) -> Unit,
    onReadOnline: (chapterUrl: String, label: String, mangaKey: String) -> Unit,
    onCheckNew: (String) -> Unit,
    onOpenSource: (source: String, id: String) -> Unit,
) {
    val container = appContainer()
    val all by container.library.manga.collectAsStateWithLifecycle()
    val readUrls by container.library.readUrls.collectAsStateWithLifecycle()
    val manga = all.firstOrNull { it.key == key }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val messages = LocalAppMessages.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    val library = container.library
    // Chapter URLs picked by a long press; empty means the normal view.
    var selected by remember { mutableStateOf(emptySet<String>()) }
    // The chapter waiting to be translated while the "Kazeko is needed" dialog shows.
    var kazekoMissing by remember { mutableStateOf<LibraryChapter?>(null) }
    val selecting = selected.isNotEmpty()
    val oldestFirst by container.settings.oldestFirst.flow
        .collectAsStateWithLifecycle()
    val hideRead by container.settings.hideRead.flow
        .collectAsStateWithLifecycle()
    BackHandler(enabled = selecting) { selected = emptySet() }

    // Removal is immediate in the list; the files go only once the Undo message has passed.
    fun removeWithUndo(
        text: String,
        remove: suspend () -> LibraryManga?,
        chapters: (LibraryManga) -> List<LibraryChapter>,
    ) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        container.appScope.launch {
            val before = remove() ?: return@launch
            messages.showUndo(
                text,
                resources.getString(R.string.undo),
                onUndo = { library.restore(before) },
                onFinal = { library.purgeChapters(chapters(before)) },
            )
        }
    }

    fun toggle(chapter: LibraryChapter) {
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        selected = if (chapter.url in selected) selected - chapter.url else selected + chapter.url
    }

    fun share(
        chapters: List<LibraryChapter>,
        format: ShareActions.ExportFormat,
    ) {
        val title = manga?.title.orEmpty()
        val quality = PdfQuality.fromSetting(container.settings.pdfQuality.value)
        scope.launch {
            try {
                ShareActions.shareChapters(context, chapters.map { it to "$title ${it.label}" }, format, quality)
            } catch (e: IOException) {
                Log.w(TAG, "Export failed", e)
                messages.show(resources.getString(R.string.export_failed, e.message.orEmpty()))
            }
        }
    }

    fun mergeAndShare(
        chapters: List<LibraryChapter>,
        format: ShareActions.ExportFormat,
    ) {
        val title = manga?.title.orEmpty()
        val quality = PdfQuality.fromSetting(container.settings.pdfQuality.value)
        // Chapters are stored newest-first; merge oldest-first so pages read in volume order.
        val ordered = chapters.reversed()
        val name = "$title (${ordered.size} chapters)"
        scope.launch {
            try {
                ShareActions.mergeAndShareChapters(context, ordered, name, format, quality)
            } catch (e: IOException) {
                Log.w(TAG, "Merge export failed", e)
                messages.show(resources.getString(R.string.export_failed, e.message.orEmpty()))
            }
        }
    }

    fun translate(chapter: LibraryChapter) {
        val current = manga ?: return
        scope.launch {
            try {
                ShareActions.sendToKazeko(context, chapter, current.title, current.coverUrl)
            } catch (e: IOException) {
                Log.w(TAG, "Translate share failed", e)
                messages.show(resources.getString(R.string.export_failed, e.message.orEmpty()))
            }
        }
    }

    fun delete(chapters: List<LibraryChapter>) {
        val urls = chapters.map { it.url }.toSet()
        val text =
            chapters.singleOrNull()?.let { resources.getString(R.string.chapter_deleted, it.label) }
                ?: resources.getQuantityString(R.plurals.chapters_deleted, chapters.size, chapters.size)
        removeWithUndo(
            text,
            remove = { library.removeChapters(key, urls) },
            chapters = { before -> before.chapters.filter { it.url in urls } },
        )
    }
    kazekoMissing?.let { chapter ->
        KazekoMissingDialog(
            onGetKazeko = {
                kazekoMissing = null
                context.startActivity(Intent(Intent.ACTION_VIEW, ShareActions.KAZEKO_SITE.toUri()))
            },
            onShareElsewhere = {
                kazekoMissing = null
                translate(chapter)
            },
            onDismiss = { kazekoMissing = null },
        )
    }
    Scaffold(
        topBar = {
            if (selecting && manga != null) {
                val picked = manga.chapters.filter { it.url in selected }
                TopAppBar(
                    title = { Text(pluralStringResource(R.plurals.selected_count, selected.size, selected.size)) },
                    navigationIcon = {
                        IconButton(
                            onClick = { selected = emptySet() },
                        ) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) }
                    },
                    actions = {
                        IconButton(onClick = { selected = manga.chapters.map { it.url }.toSet() }) {
                            Icon(Icons.Rounded.SelectAll, stringResource(R.string.select_all))
                        }
                        IconButton(onClick = {
                            share(picked, ShareActions.ExportFormat.CBZ)
                            selected = emptySet()
                        }) { Icon(Icons.Rounded.Archive, stringResource(R.string.share_cbz_full)) }
                        IconButton(onClick = {
                            share(picked, ShareActions.ExportFormat.PDF)
                            selected = emptySet()
                        }) { Icon(Icons.Rounded.PictureAsPdf, stringResource(R.string.share_pdf)) }
                        if (picked.size > 1) {
                            var mergeMenu by remember { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { mergeMenu = true }) {
                                    Icon(Icons.AutoMirrored.Rounded.LibraryBooks, stringResource(R.string.merge_volume))
                                }
                                DropdownMenu(expanded = mergeMenu, onDismissRequest = { mergeMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.merge_as_pdf)) },
                                        leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                                        onClick = {
                                            mergeMenu = false
                                            mergeAndShare(picked, ShareActions.ExportFormat.PDF)
                                            selected = emptySet()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.merge_as_cbz)) },
                                        leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                        onClick = {
                                            mergeMenu = false
                                            mergeAndShare(picked, ShareActions.ExportFormat.CBZ)
                                            selected = emptySet()
                                        },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = {
                            delete(picked)
                            selected = emptySet()
                        }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error) }
                    },
                )
            } else {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                    },
                    actions = {
                        if (manga != null) {
                            ChapterViewMenu(
                                oldestFirst = oldestFirst,
                                onOldestFirst = container.settings.oldestFirst::set,
                                hideRead = hideRead,
                                onHideRead = container.settings.hideRead::set,
                            )
                            IconButton(onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                scope.launch {
                                    val ref = MangaRef(manga.key, manga.title, manga.site, manga.url, manga.coverUrl)
                                    val saved = library.toggleBookmark(ref, manga.sourceId)
                                    messages.show(
                                        resources.getString(if (saved) R.string.bookmark_added else R.string.bookmark_removed),
                                    )
                                    if (!saved && manga.chapters.isEmpty()) onBack()
                                }
                            }) {
                                Icon(
                                    if (manga.bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    stringResource(if (manga.bookmarked) R.string.bookmark_remove else R.string.bookmark_add),
                                )
                            }
                            IconButton(onClick = {
                                removeWithUndo(
                                    resources.getString(R.string.manga_deleted, manga.title),
                                    remove = { library.removeManga(key) },
                                    chapters = { removed -> removed.chapters },
                                )
                                onBack()
                            }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete_manga)) }
                        }
                    },
                )
            }
        },
    ) { padding ->
        if (manga == null) return@Scaffold
        val hasNativeSource = manga.sourceId.isNotEmpty() && container.source(manga.site) != null
        LazyColumn(
            contentPadding = screenContentPadding(padding, bottom = padding.calculateBottomPadding() + Dimens.SpaceXl),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        ) {
            item {
                val target = ReadingProgress.continueTarget(manga, readUrls)
                Header(
                    manga = manga,
                    hasNativeSource = hasNativeSource,
                    continueTarget = target,
                    onContinue = {
                        val local = target?.local
                        when {
                            local != null -> onRead(local, manga.key)
                            target != null -> onReadOnline(target.chapterUrl, target.label, manga.key)
                        }
                    },
                    onCategory = { cat -> scope.launch { library.setCategory(manga.key, cat) } },
                    onBrowseChapters = {
                        if (hasNativeSource) {
                            onOpenSource(manga.site, manga.sourceId)
                        } else {
                            onCheckNew(manga.url)
                        }
                    },
                    modifier = Modifier.padding(bottom = Dimens.SpaceM),
                )
            }
            if (manga.chapters.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.library_bookmarked_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val shown =
                manga.chapters
                    .filterNot { hideRead && (it.url in readUrls || it.url in manga.readChapters) }
                    .let { if (oldestFirst) it.reversed() else it }
            items(shown, key = { it.url }) { chapter ->
                val isRead = chapter.url in readUrls || chapter.url in manga.readChapters
                SwipeChapter(
                    isRead = isRead,
                    enabled = !selecting,
                    onToggleRead = { scope.launch { library.toggleChapterRead(chapter.url, manga.key) } },
                    onDelete = { delete(listOf(chapter)) },
                ) {
                    ChapterCard(
                        chapter = chapter,
                        isRead = isRead,
                        selecting = selecting,
                        isSelected = chapter.url in selected,
                        onClick = { if (selecting) toggle(chapter) else onRead(chapter, manga.key) },
                        onLongClick = { toggle(chapter) },
                        onTranslate = {
                            if (ShareActions.isKazekoInstalled(context)) {
                                translate(chapter)
                            } else {
                                kazekoMissing = chapter
                            }
                        },
                        onToggleRead = {
                            scope.launch { library.toggleChapterRead(chapter.url, manga.key) }
                        },
                        onMarkPrevious = {
                            val urls = ReadingProgress.upToAndIncluding(manga.chapters.map { it.url }, chapter.url)
                            scope.launch {
                                library.markChaptersRead(manga.key, urls)
                                messages.show(resources.getQuantityString(R.plurals.chapters_marked_read, urls.size, urls.size))
                            }
                        },
                        onShare = { format -> share(listOf(chapter), format) },
                        onDelete = { delete(listOf(chapter)) },
                    )
                }
            }
        }
    }
}

private const val TAG = "LibraryDetail"

/** Long titles are cut here so the cover and buttons stay in view. */
private const val TITLE_MAX_LINES = 4

/** Site keys shown with their usual spelling; others get a capital first letter. */
private val SITE_NAMES = mapOf("mangadex" to "MangaDex", "weebcentral" to "Weeb Central", "rawkuma" to "Rawkuma")

private fun siteName(site: String) = SITE_NAMES[site.lowercase()] ?: site.replaceFirstChar { it.uppercase() }

@Composable
private fun Header(
    manga: LibraryManga,
    hasNativeSource: Boolean,
    continueTarget: ContinueTarget?,
    onContinue: () -> Unit,
    onCategory: (String) -> Unit,
    onBrowseChapters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceL)) {
            Cover(
                manga.coverUrl ?: manga.chapters.firstOrNull()?.let { chapterThumbnail(context, it) },
                Modifier.width(Dimens.DetailCoverWidth),
            )
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                Text(
                    manga.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = TITLE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                val size by produceState(0L, manga.chapters) {
                    value = withContext(Dispatchers.IO) { StorageUsage.bytes(manga.chapters) }
                }
                Text(
                    listOf(
                        siteName(manga.site),
                        if (size > 0) Formatter.formatShortFileSize(context, size) else "",
                        if (manga.chapters.isEmpty() && manga.bookmarked) {
                            stringResource(R.string.bookmarked_label)
                        } else {
                            pluralStringResource(R.plurals.chapter_count, manga.chapters.size, manga.chapters.size)
                        },
                    ).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (continueTarget != null) {
                    Button(onClick = onContinue) {
                        Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(Dimens.IconXs))
                        Spacer(Modifier.width(Dimens.SpaceS))
                        Text(stringResource(R.string.continue_reading), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (continueTarget.label.isNotEmpty()) {
                        Text(
                            continueTarget.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (hasNativeSource || manga.url.isNotEmpty()) {
                    FilledTonalButton(onClick = onBrowseChapters) {
                        Text(stringResource(if (hasNativeSource) R.string.browse_chapters else R.string.check_new_chapters))
                    }
                }
            }
        }
        val settings = appContainer().settings
        val custom by settings.customCategories.flow
            .collectAsStateWithLifecycle()
        var editing by remember { mutableStateOf(false) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            (BUILT_IN_CATEGORIES.map { it.first } + Settings.splitLines(custom)).forEach { cat ->
                val active = manga.category == cat
                FilterChip(
                    selected = active,
                    onClick = { onCategory(if (active) LibraryStore.CATEGORY_NONE else cat) },
                    label = { Text(categoryLabel(cat)) },
                )
            }
            AssistChip(
                onClick = { editing = true },
                label = { Text(stringResource(R.string.categories_edit)) },
                leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(Dimens.IconXs)) },
            )
        }
        if (editing) CategoriesDialog(onDismiss = { editing = false })
    }
}

@Composable
private fun ChapterCard(
    chapter: LibraryChapter,
    isRead: Boolean,
    selecting: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTranslate: () -> Unit,
    onToggleRead: () -> Unit,
    onMarkPrevious: () -> Unit,
    onShare: (ShareActions.ExportFormat) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(Corners.Card)
    val border = if (isSelected) BorderStroke(Dimens.SelectedBorder, MaterialTheme.colorScheme.primary) else null
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(Dimens.SpaceM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        val thumbnail = remember(chapter.directory, chapter.pdfPath, chapter.cbzPath) { chapterThumbnail(context, chapter) }
        Cover(thumbnail, Modifier.width(Dimens.DownloadCover))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            Text(
                chapter.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val info =
                listOf(
                    pluralStringResource(R.plurals.pages_label, chapter.pages, chapter.pages),
                    when {
                        chapter.isPdf -> stringResource(R.string.format_pdf)
                        chapter.isCbz -> stringResource(R.string.format_cbz)
                        else -> ""
                    },
                    ChapterDate.format(chapter.downloadedAt),
                    if (isRead) stringResource(R.string.chapter_read_badge) else "",
                ).filter { it.isNotEmpty() }.joinToString(" · ")
            Text(
                info,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selecting) {
            Icon(
                if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Row
        }
        val translateLabel = stringResource(R.string.send_to_kazeko_full)
        FilledTonalButton(
            onClick = onTranslate,
            contentPadding = PaddingValues(horizontal = Dimens.SpaceM),
            modifier = Modifier.height(Dimens.SmallButton).semantics { contentDescription = translateLabel },
        ) {
            Icon(Icons.Rounded.Translate, null, Modifier.size(Dimens.IconXs))
            Spacer(Modifier.width(Dimens.SpaceXs))
            Text(stringResource(R.string.translate), style = MaterialTheme.typography.labelMedium)
        }
        ChapterMenu(isRead, onToggleRead, onMarkPrevious, onShare, onDelete)
    }
}

@Composable
private fun ChapterMenu(
    isRead: Boolean,
    onToggleRead: () -> Unit,
    onMarkPrevious: () -> Unit,
    onShare: (ShareActions.ExportFormat) -> Unit,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.more_actions)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (isRead) R.string.mark_unread else R.string.mark_read)) },
                leadingIcon = { Icon(Icons.Rounded.Done, null) },
                onClick = {
                    open = false
                    onToggleRead()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.mark_previous_read)) },
                leadingIcon = { Icon(Icons.Rounded.DoneAll, null) },
                onClick = {
                    open = false
                    onMarkPrevious()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share_cbz_full)) },
                leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                onClick = {
                    open = false
                    onShare(ShareActions.ExportFormat.CBZ)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share_pdf)) },
                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                onClick = {
                    open = false
                    onShare(ShareActions.ExportFormat.PDF)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    open = false
                    onDelete()
                },
            )
        }
    }
}

/** Adds and removes custom categories; removing one takes it off every manga. */
@Composable
private fun CategoriesDialog(onDismiss: () -> Unit) {
    val container = appContainer()
    val settings = container.settings
    val custom by settings.customCategories.flow
        .collectAsStateWithLifecycle()
    val names = Settings.splitLines(custom)
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.categories_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                names.forEach { category ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(category, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = {
                            settings.removeCategory(category)
                            container.appScope.launch { container.library.clearCategory(category) }
                        }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.categories_new)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    settings.addCategory(name)
                    name = ""
                },
                enabled = isValidCustomCategory(name, names),
            ) { Text(stringResource(R.string.categories_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

/** Toolbar menu for chapter order and hiding read chapters. */
@Composable
private fun ChapterViewMenu(
    oldestFirst: Boolean,
    onOldestFirst: (Boolean) -> Unit,
    hideRead: Boolean,
    onHideRead: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.chapter_view)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chapters_oldest_first)) },
                trailingIcon = { Checkbox(checked = oldestFirst, onCheckedChange = null) },
                onClick = { onOldestFirst(!oldestFirst) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chapters_hide_read)) },
                trailingIcon = { Checkbox(checked = hideRead, onCheckedChange = null) },
                onClick = { onHideRead(!hideRead) },
            )
        }
    }
}

/** Swipe right toggles read, swipe left deletes (the caller shows Undo). */
@Composable
private fun SwipeChapter(
    isRead: Boolean,
    enabled: Boolean,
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
                // Always spring back; a deleted row leaves the list on its own.
                false
            },
        )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = enabled,
        enableDismissFromEndToStart = enabled,
        backgroundContent = {
            val direction = state.dismissDirection
            val (icon, alignment, tint) =
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd ->
                        Triple(
                            if (isRead) Icons.Rounded.RemoveDone else Icons.Rounded.Done,
                            Alignment.CenterStart,
                            MaterialTheme.colorScheme.onSurface,
                        )
                    SwipeToDismissBoxValue.EndToStart -> Triple(Icons.Rounded.Delete, Alignment.CenterEnd, MaterialTheme.colorScheme.error)
                    SwipeToDismissBoxValue.Settled -> Triple(null, Alignment.Center, MaterialTheme.colorScheme.onSurface)
                }
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(Corners.Card))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = Dimens.SpaceL),
                contentAlignment = alignment,
            ) {
                if (icon != null) Icon(icon, null, tint = tint)
            }
        },
    ) { content() }
}

/** Shown when Translate is tapped without Kazeko installed. */
@Composable
private fun KazekoMissingDialog(
    onGetKazeko: () -> Unit,
    onShareElsewhere: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Translate, null) },
        title = { Text(stringResource(R.string.kazeko_needed_title)) },
        text = { Text(stringResource(R.string.kazeko_needed_body)) },
        confirmButton = { TextButton(onClick = onGetKazeko) { Text(stringResource(R.string.kazeko_get)) } },
        dismissButton = { TextButton(onClick = onShareElsewhere) { Text(stringResource(R.string.kazeko_share_elsewhere)) } },
    )
}
