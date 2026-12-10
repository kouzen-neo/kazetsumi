package com.kazetsumi.app.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.kazetsumi.app.R
import com.kazetsumi.app.library.ChapterFiles

/** Webtoon-style reader: pages stacked vertically; a tap shows or hides the bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    directory: String,
    onBack: () -> Unit,
) {
    val pages = remember(directory) { ChapterFiles.pages(directory) }
    val listState = rememberLazyListState()
    var chrome by remember { mutableStateOf(true) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, indication = null) { chrome = !chrome },
    ) {
        // Read through derivedStateOf so scrolling recomposes only when the page number changes.
        val currentPage by remember { derivedStateOf { listState.firstVisibleItemIndex } }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(pages, key = { it.path }) { page ->
                AsyncImage(
                    model = page,
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut()) {
            TopAppBar(
                title = { Text("${currentPage + 1} / ${pages.size}") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
            )
        }
    }
}
