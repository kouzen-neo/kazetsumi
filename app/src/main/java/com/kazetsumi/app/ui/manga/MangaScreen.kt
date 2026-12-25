package com.kazetsumi.app.ui.manga

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.MangaChapter
import com.kazetsumi.app.library.ReadingProgress
import com.kazetsumi.app.share.ExportFormat
import com.kazetsumi.app.share.ShareActions
import com.kazetsumi.app.ui.components.CenteredLoading
import com.kazetsumi.app.ui.components.ErrorBlock
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.components.rememberActiveDownloads
import com.kazetsumi.app.ui.components.rememberDownloadStarter
import com.kazetsumi.app.ui.theme.Dimens

/**
 * The page of one manga, wherever it was opened from: every chapter the site lists together with
 * the downloaded ones. Tapping a chapter reads it; a long press starts a selection.
 */
@Composable
fun MangaScreen(
    target: MangaTarget,
    onBack: () -> Unit,
    onOpenBrowser: (String) -> Unit,
    onReadChapter: (chapterUrl: String, label: String, mangaKey: String) -> Unit,
) {
    val container = appContainer()
    val viewModel = appViewModel(key = target.toString()) { MangaViewModel(it, target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val library by container.library.manga.collectAsStateWithLifecycle()
    val readUrls by container.library.readUrls.collectAsStateWithLifecycle()
    val downloads by rememberActiveDownloads()
    val context = LocalContext.current
    val resources = LocalResources.current
    val messages = LocalAppMessages.current
    val actions = rememberMangaActions()
    val startDownload = rememberDownloadStarter()

    val ref = state.ref
    val mangaKey = ref?.key.orEmpty()
    val saved = library.firstOrNull { it.key == mangaKey }
    val chapters = remember(state.online, saved?.chapters) { MangaChapter.merge(state.online, saved?.chapters.orEmpty()) }
    val saver = rememberChapterSaver(ref?.title.orEmpty())
    val kazekoInstalled = remember { ShareActions.isKazekoInstalled(context) }
    val (view, onViewChange) = rememberChapterView()
    // Null outside selection mode.
    var selection by remember { mutableStateOf<Set<String>?>(null) }
    var pickSite by remember { mutableStateOf(false) }
    var pickCategory by remember { mutableStateOf(false) }

    fun isRead(url: String) = url in readUrls || saved?.readChapters?.contains(url) == true

    fun toggleSelected(url: String) {
        val current = selection.orEmpty()
        selection = (if (url in current) current - url else current + url).ifEmpty { null }
    }

    fun download(picked: List<MangaChapter>) = startDownload { viewModel.download(picked.filterNot { downloads[it.url]?.active == true }) }

    BackHandler(enabled = selection != null) { selection = null }
    LaunchedEffect(state.queuedChapter) {
        val queued = state.queuedChapter ?: return@LaunchedEffect
        messages.show(resources.getString(R.string.chapter_queued, queued))
        onBack()
    }
    if (pickSite && ref != null) {
        OtherSitePicker(
            title = ref.title,
            onPick = {
                pickSite = false
                onOpenBrowser(it)
            },
            onDismiss = { pickSite = false },
        )
    }
    if (pickCategory && saved != null) {
        CategoryDialog(
            selected = saved.category,
            onSelect = {
                pickCategory = false
                actions.setCategory(saved.key, it)
            },
            onDismiss = { pickCategory = false },
        )
    }

    val list = rememberLazyListState()
    val headerHidden by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    val searchOtherSites = { pickSite = true }.takeIf { state.sourceId.isNotEmpty() && state.details != null }
    Scaffold(
        topBar = {
            val selected = selection
            if (selected != null) {
                val picked = chapters.filter { it.url in selected }
                val pickedFiles = picked.mapNotNull { it.local }
                SelectionTopBar(
                    selected.size,
                    selectionActions(
                        picked = picked,
                        pickedFiles = pickedFiles,
                        saver = saver,
                        onClose = { selection = null },
                        onSelectAll = { selection = chapters.shownIn(view, ::isRead).map { it.url }.toSet() },
                        onDownload = { download(picked) },
                        onDelete = { actions.delete(pickedFiles, mangaKey) },
                        onMarkRead = { actions.markRead(picked.map { it.url }, mangaKey) },
                    ),
                )
            } else {
                MangaTopBar(
                    title = if (headerHidden) ref?.title.orEmpty() else "",
                    bookmarked = saved?.bookmarked == true,
                    actions =
                        MangaTopBarActions(
                            onBack = onBack,
                            onDownloadNext =
                                { count: Int ->
                                    startDownload { viewModel.downloadNextUnread(chapters, count, ::isRead) }
                                }.takeIf { state.online.isNotEmpty() },
                            onBookmark = ref?.let { { actions.toggleBookmark(it, state.sourceId) } },
                            onSelect = { selection = emptySet<String>() }.takeIf { chapters.isNotEmpty() },
                            onCategory = { pickCategory = true }.takeIf { saved != null },
                            onSearchOtherSites = searchOtherSites,
                            onDelete =
                                saved?.let {
                                    {
                                        actions.deleteManga(it)
                                        onBack()
                                    }
                                },
                        ),
                )
            }
        },
    ) { padding ->
        if (ref == null) {
            val error = state.error
            if (error == null) CenteredLoading() else ErrorBlock(mangaErrorText(error), viewModel::load, Modifier.padding(padding))
            return@Scaffold
        }
        val shown = remember(chapters, view, readUrls, saved?.readChapters) { chapters.shownIn(view, ::isRead) }
        val note = missingChaptersText(state)
        val inset = Modifier.padding(horizontal = Dimens.ScreenMargin)
        LazyColumn(
            state = list,
            contentPadding =
                PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + Dimens.NavBarClearance),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                val next =
                    remember(chapters, readUrls, saved) {
                        ReadingProgress.continueTarget(chapters, saved?.lastReadChapterUrl.orEmpty(), ::isRead)
                    }
                MangaHeader(
                    info = mangaInfo(state, saved),
                    readButton = next?.let { ReadButton(chapters.any { isRead(it.url) } || saved?.lastReadChapterUrl == it.url, it.label) },
                    onRead = { next?.let { onReadChapter(it.url, it.label, mangaKey) } },
                    onCheckNew = (viewModel::load).takeIf { viewModel.canCheckLink && !state.loaded && target is MangaTarget.Saved },
                    checking = state.loading,
                    modifier = inset.padding(bottom = Dimens.SpaceM),
                )
            }
            if (note != null) {
                item(key = "note") {
                    val search = searchOtherSites.takeIf { state.publisher != PublisherSupport.CHECKING }
                    MissingChaptersNote(note, search, inset.padding(bottom = Dimens.SpaceM))
                }
            }
            state.error?.let { error -> item(key = "error") { ErrorBlock(mangaErrorText(error), viewModel::load) } }
            if (chapters.isNotEmpty()) {
                item(key = "count") {
                    ChapterCount(chapters.size, saved?.chapters.orEmpty(), view, onViewChange, modifier = inset)
                }
            }
            if (state.loading) {
                item(key = "loading") {
                    if (chapters.isEmpty()) {
                        CenteredLoading(Modifier.padding(Dimens.SpaceXl))
                    } else {
                        LinearProgressIndicator(inset.fillMaxWidth())
                    }
                }
            } else if (chapters.isEmpty() && state.error == null && state.sourceId.isEmpty()) {
                item(key = "empty") {
                    Text(stringResource(R.string.no_downloads_yet), inset, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(shown, key = { it.url }) { chapter ->
                val local = chapter.local
                ChapterRow(
                    chapter = chapter,
                    isRead = isRead(chapter.url),
                    download = downloads[chapter.url],
                    kazekoInstalled = kazekoInstalled,
                    selected = selection?.contains(chapter.url),
                    onClick = {
                        if (selection != null) toggleSelected(chapter.url) else onReadChapter(chapter.url, chapter.label, mangaKey)
                    },
                    onLongClick = { toggleSelected(chapter.url) },
                    actions =
                        ChapterRowActions(
                            onToggleRead = { actions.toggleRead(chapter.url, mangaKey) },
                            onMarkPrevious = {
                                actions.markRead(ReadingProgress.upToAndIncluding(chapters.map { it.url }, chapter.url), mangaKey)
                            },
                            onDownload = { download(listOf(chapter)) },
                            onSave = { format -> saver.save(listOfNotNull(local), format) },
                            onSendPages = { local?.let { actions.sendPages(it, ref) } },
                            onDelete = { actions.delete(listOfNotNull(local), mangaKey) },
                        ),
                )
            }
        }
    }
}

/** Selection bar actions that end the selection once they start; those that cannot apply are null. */
private fun selectionActions(
    picked: List<MangaChapter>,
    pickedFiles: List<LibraryChapter>,
    saver: ChapterSaver,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onMarkRead: () -> Unit,
): SelectionActions {
    fun closing(action: () -> Unit) =
        {
            action()
            onClose()
        }
    val oldestFirst = pickedFiles.reversed()
    return SelectionActions(
        onClose = onClose,
        onSelectAll = onSelectAll,
        onDownload = closing(onDownload).takeIf { picked.any { !it.isDownloaded } },
        onDelete = closing(onDelete).takeIf { pickedFiles.isNotEmpty() },
        onMarkRead = closing(onMarkRead),
        onSave = { format: ExportFormat -> closing { saver.save(oldestFirst, format) }() }.takeIf { pickedFiles.isNotEmpty() },
        onSaveMerged = { format: ExportFormat -> closing { saver.saveMerged(oldestFirst, format) }() }.takeIf { pickedFiles.size > 1 },
    )
}
