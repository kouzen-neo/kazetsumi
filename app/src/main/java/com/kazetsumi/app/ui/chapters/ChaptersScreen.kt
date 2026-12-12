package com.kazetsumi.app.ui.chapters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.R
import com.kazetsumi.app.download.DownloadRequest
import com.kazetsumi.app.engine.ChapterInfo
import com.kazetsumi.app.engine.ChapterList
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.ui.components.CenteredLoading
import com.kazetsumi.app.ui.components.ChapterDate
import com.kazetsumi.app.ui.components.ChapterSelectRow
import com.kazetsumi.app.ui.components.DownloadSelectionButton
import com.kazetsumi.app.ui.components.ErrorBlock
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.SelectionHeader
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.components.chapterLabeler
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.errorText
import com.kazetsumi.app.ui.theme.Dimens
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChaptersState(
    val loading: Boolean = true,
    val list: ChapterList? = null,
    val selected: Set<String> = emptySet(),
    /** A chapter link was queued straight away; the screen closes itself. */
    val queuedChapter: String? = null,
)

/** Chapters behind any link gallery-dl supports (pasted, shared, or from the Browser). */
class ChaptersViewModel(
    private val container: AppContainer,
    private val url: String,
) : ViewModel() {
    private val _state = MutableStateFlow(ChaptersState())
    val state: StateFlow<ChaptersState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val list = container.engine.listChapters(url, container.engineOptions())
            _state.update { ChaptersState(loading = false, list = list) }
        }
    }

    /** A link to one chapter downloads at once; there is nothing to choose. */
    fun queueSingleChapter(label: (ChapterInfo) -> String) {
        val list = _state.value.list ?: return
        if (!list.isSingleChapter || _state.value.queuedChapter != null) return
        val chapter = list.chapters.first()
        _state.update { it.copy(selected = setOf(chapter.url)) }
        download(label)
        _state.update { it.copy(queuedChapter = label(chapter)) }
    }

    fun toggle(chapterUrl: String) =
        _state.update { it.copy(selected = if (chapterUrl in it.selected) it.selected - chapterUrl else it.selected + chapterUrl) }

    fun selectAll(all: Boolean) =
        _state.update { s ->
            s.copy(
                selected =
                    if (all) {
                        s.list
                            ?.chapters
                            .orEmpty()
                            .map { it.url }
                            .toSet()
                    } else {
                        emptySet()
                    },
            )
        }

    fun download(label: (ChapterInfo) -> String): Int {
        val current = _state.value
        val list = current.list ?: return 0
        val ref = MangaRef(MangaRef.keyFor(list.site, url), list.mangaTitle, list.site, url, null)
        val requests =
            list.chapters
                .filter { it.url in current.selected }
                .reversed()
                .map { DownloadRequest(it.url, label(it), ref, language = it.language) }
        container.enqueue(requests)
        _state.update { it.copy(selected = emptySet()) }
        return requests.size
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChaptersScreen(
    url: String,
    onBack: () -> Unit,
    onReadChapter: (chapterUrl: String, label: String, mangaKey: String) -> Unit,
) {
    val container = appContainer()
    val viewModel = appViewModel(key = "chapters-$url") { ChaptersViewModel(it, url) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val readUrls by container.library.readUrls.collectAsStateWithLifecycle()
    val labeler = chapterLabeler()
    val label = { chapter: ChapterInfo -> labeler("", chapter.number, chapter.title) }
    val list = state.list
    val mangaKey = list?.let { MangaRef.keyFor(it.site, url) }.orEmpty()
    val resources = LocalResources.current
    val messages = LocalAppMessages.current
    LaunchedEffect(list) { if (list != null) viewModel.queueSingleChapter(label) }
    LaunchedEffect(state.queuedChapter) {
        val queued = state.queuedChapter ?: return@LaunchedEffect
        messages.show(resources.getString(R.string.chapter_queued, queued))
        onBack()
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(list?.mangaTitle?.ifEmpty { null } ?: url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
        floatingActionButton = { DownloadSelectionButton(state.selected.size) { viewModel.download(label) } },
    ) { padding ->
        if (state.loading || list == null) {
            CenteredLoading()
            return@Scaffold
        }
        LazyColumn(
            contentPadding = screenContentPadding(padding, bottom = padding.calculateBottomPadding() + Dimens.NavBarClearance),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        ) {
            list.failure?.let { failure -> item { ErrorBlock(errorText(failure), viewModel::load) } }
            if (list.chapters.isNotEmpty()) {
                item {
                    SelectionHeader(
                        title = "${list.site} · ${list.chapters.size}",
                        allSelected = state.selected.size == list.chapters.size,
                        onSelectAll = viewModel::selectAll,
                    )
                }
            } else if (list.failure == null) {
                item { Text(stringResource(R.string.error_not_found), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(list.chapters, key = { it.url }) { chapter ->
                val chapterTitle = label(chapter)
                val date = ChapterDate.format(chapter.publishedAt)
                val details =
                    listOf(
                        chapter.language.uppercase(),
                        if (chapter.pageCount > 0) {
                            pluralStringResource(R.plurals.pages_label, chapter.pageCount, chapter.pageCount)
                        } else {
                            ""
                        },
                        date,
                    ).filter { it.isNotEmpty() }
                        .joinToString(" · ")
                ChapterSelectRow(
                    label = chapterTitle,
                    details = details,
                    selected = chapter.url in state.selected,
                    read = chapter.url in readUrls,
                    onRead = { onReadChapter(chapter.url, chapterTitle, mangaKey) },
                    onToggle = { viewModel.toggle(chapter.url) },
                )
            }
        }
    }
}
