package com.kazetsumi.app.ui.library

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.PdfPages
import com.kazetsumi.app.ui.components.CoverTile
import com.kazetsumi.app.ui.components.EmptyState
import com.kazetsumi.app.ui.components.ScreenHeader
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.theme.Dimens
import java.io.File

private enum class LibraryFilter { ALL, BOOKMARKED, DOWNLOADED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpen: (String) -> Unit,
    onBrowse: () -> Unit,
) {
    val manga by appContainer().library.manga.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    val showFilters = manga.any { it.bookmarked }
    val visible =
        when (if (showFilters) filter else LibraryFilter.ALL) {
            LibraryFilter.ALL -> manga
            LibraryFilter.BOOKMARKED -> manga.filter { it.bookmarked }
            LibraryFilter.DOWNLOADED -> manga.filter { it.chapters.isNotEmpty() }
        }
    Scaffold(
        topBar = {
            ScreenHeader(
                title = stringResource(R.string.tab_library),
                subtitle = if (manga.isEmpty()) null else pluralStringResource(R.plurals.title_count, manga.size, manga.size),
            )
        },
    ) { padding ->
        if (manga.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.CollectionsBookmark,
                title = stringResource(R.string.library_empty_title),
                body = stringResource(R.string.library_empty_body),
                actionLabel = stringResource(R.string.library_empty_action),
                onAction = onBrowse,
                modifier = Modifier.padding(padding).padding(bottom = Dimens.NavBarClearance),
            )
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            if (showFilters) {
                Row(
                    Modifier.padding(horizontal = Dimens.ScreenMargin, vertical = Dimens.SpaceXs),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                ) {
                    FilterChip(
                        selected = filter == LibraryFilter.ALL,
                        onClick = { filter = LibraryFilter.ALL },
                        label = { Text(stringResource(R.string.library_filter_all)) },
                    )
                    FilterChip(
                        selected = filter == LibraryFilter.BOOKMARKED,
                        onClick = { filter = LibraryFilter.BOOKMARKED },
                        label = { Text(stringResource(R.string.library_filter_bookmarked)) },
                    )
                    FilterChip(
                        selected = filter == LibraryFilter.DOWNLOADED,
                        onClick = { filter = LibraryFilter.DOWNLOADED },
                        label = { Text(stringResource(R.string.library_filter_downloaded)) },
                    )
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(Dimens.CoverMinWidth),
                modifier = Modifier.fillMaxSize(),
                contentPadding = screenContentPadding(PaddingValues(), bottom = Dimens.NavBarClearance, extraTop = Dimens.SpaceS),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
            ) {
                items(visible, key = { it.key }) { item ->
                    val subtitle =
                        when {
                            item.chapters.isEmpty() && item.bookmarked -> stringResource(R.string.bookmarked_label)
                            item.bookmarked ->
                                "${pluralStringResource(R.plurals.chapter_count, item.chapters.size, item.chapters.size)} · " +
                                    stringResource(R.string.bookmarked_label)
                            else -> pluralStringResource(R.plurals.chapter_count, item.chapters.size, item.chapters.size)
                        }
                    CoverTile(
                        cover = item.coverUrl ?: item.chapters.firstOrNull()?.let { chapterThumbnail(context, it) },
                        title = item.title,
                        subtitle = subtitle,
                        onClick = { onOpen(item.key) },
                    )
                }
            }
        }
    }
}

/** Thumbnail for a downloaded chapter: first image file, or page 0 of its PDF. */
internal fun chapterThumbnail(
    context: Context,
    chapter: LibraryChapter,
): File? =
    if (chapter.isPdf) {
        PdfPages.thumbnail(context, chapter.pdfPath)
    } else {
        ChapterFiles.pages(chapter.directory).firstOrNull()
    }
