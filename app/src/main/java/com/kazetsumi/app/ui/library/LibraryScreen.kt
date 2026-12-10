package com.kazetsumi.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.ui.components.CoverTile
import com.kazetsumi.app.ui.components.EmptyState
import com.kazetsumi.app.ui.components.ScreenHeader
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpen: (String) -> Unit,
    onBrowse: () -> Unit,
) {
    val manga by appContainer().library.manga.collectAsStateWithLifecycle()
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
        LazyVerticalGrid(
            columns = GridCells.Adaptive(Dimens.CoverMinWidth),
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(padding, bottom = Dimens.NavBarClearance),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            items(manga, key = { it.key }) { item ->
                CoverTile(
                    cover = item.coverUrl ?: item.chapters.firstOrNull()?.let { firstPage(it.directory) },
                    title = item.title,
                    subtitle = pluralStringResource(R.plurals.chapter_count, item.chapters.size, item.chapters.size),
                    onClick = { onOpen(item.key) },
                )
            }
        }
    }
}

/** Covers for sites without cover art: the first page of the newest chapter. */
internal fun firstPage(directory: String) = ChapterFiles.pages(directory).firstOrNull()
