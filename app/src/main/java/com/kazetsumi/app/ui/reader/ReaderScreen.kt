package com.kazetsumi.app.ui.reader

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kazetsumi.app.R
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.engine.RemotePage
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.PdfPages
import com.kazetsumi.app.ui.components.CenteredLoading
import com.kazetsumi.app.ui.components.ErrorBlock
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.errorText
import com.kazetsumi.app.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PLACEHOLDER_ASPECT = 2f / 3f

/** Webtoon-style reader for local image folders, local PDFs, and online chapter URLs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    directory: String = "",
    pdfPath: String = "",
    onlineUrl: String = "",
    title: String = "",
    chapterUrl: String = "",
    mangaKey: String = "",
    onBack: () -> Unit,
) {
    val container = appContainer()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var chrome by remember { mutableStateOf(true) }

    val localImages = remember(directory) { if (directory.isNotEmpty()) ChapterFiles.pages(directory) else emptyList() }
    var pdfPageCount by remember(pdfPath) { mutableIntStateOf(0) }
    var remotePages by remember(onlineUrl) { mutableStateOf<List<RemotePage>>(emptyList()) }
    var onlineLoading by remember(onlineUrl) { mutableStateOf(onlineUrl.isNotEmpty()) }
    var onlineFailure by remember(onlineUrl) { mutableStateOf<EngineFailure?>(null) }
    var reloadToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(pdfPath) {
        if (pdfPath.isNotEmpty()) {
            pdfPageCount = withContext(Dispatchers.IO) { PdfPages.pageCount(pdfPath) }
        }
    }

    LaunchedEffect(onlineUrl, reloadToken) {
        if (onlineUrl.isEmpty()) return@LaunchedEffect
        onlineLoading = true
        onlineFailure = null
        val result = container.engine.listPages(onlineUrl, container.engineOptions())
        remotePages = result.pages
        onlineFailure = result.failure
        onlineLoading = false
    }

    val totalPages =
        when {
            pdfPath.isNotEmpty() -> pdfPageCount
            onlineUrl.isNotEmpty() -> remotePages.size
            else -> localImages.size
        }

    // Read through derivedStateOf so scrolling recomposes only when the page number changes.
    val currentPage by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    val reachedEnd by remember(totalPages) {
        derivedStateOf {
            totalPages > 0 &&
                (
                    totalPages == 1 ||
                        (
                            listState.layoutInfo.visibleItemsInfo
                                .lastOrNull()
                                ?.index ?: 0
                        ) >= totalPages - 1
                )
        }
    }

    val effectiveChapterUrl = chapterUrl.ifEmpty { onlineUrl }
    LaunchedEffect(reachedEnd, effectiveChapterUrl, mangaKey) {
        if (reachedEnd && effectiveChapterUrl.isNotEmpty()) {
            container.library.markChapterRead(effectiveChapterUrl, mangaKey, currentPage)
        }
    }

    val onlineImageLoader =
        remember(container.httpClient) {
            ImageLoader.Builder(context).okHttpClient { container.httpClient }.build()
        }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, indication = null) { chrome = !chrome },
    ) {
        when {
            onlineUrl.isNotEmpty() && onlineLoading -> CenteredLoading()
            onlineUrl.isNotEmpty() && onlineFailure != null ->
                Box(Modifier.fillMaxSize().padding(Dimens.SpaceL), contentAlignment = Alignment.Center) {
                    ErrorBlock(errorText(onlineFailure!!), onRetry = { reloadToken++ })
                }
            totalPages == 0 ->
                Box(Modifier.fillMaxSize().padding(Dimens.SpaceL), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.reader_empty), color = Color.White)
                }
            pdfPath.isNotEmpty() ->
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(pdfPageCount, key = { it }) { index ->
                        PdfPageImage(pdfPath, index)
                    }
                }
            onlineUrl.isNotEmpty() ->
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(remotePages, key = { "${it.page}-${it.url}" }) { page ->
                        val request =
                            remember(page) {
                                ImageRequest
                                    .Builder(context)
                                    .data(page.url)
                                    .apply { page.headers.forEach { (k, v) -> addHeader(k, v) } }
                                    .crossfade(true)
                                    .build()
                            }
                        AsyncImage(
                            model = request,
                            imageLoader = onlineImageLoader,
                            contentDescription = null,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            else ->
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(localImages, key = { it.path }) { page ->
                        AsyncImage(
                            model = page,
                            contentDescription = null,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
        }
        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut()) {
            TopAppBar(
                title = {
                    Column {
                        if (title.isNotEmpty()) {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (totalPages > 0) {
                            val pageStyle =
                                if (title.isNotEmpty()) {
                                    MaterialTheme.typography.labelMedium
                                } else {
                                    MaterialTheme.typography.titleLarge
                                }
                            Text(
                                "${(currentPage + 1).coerceAtMost(totalPages)} / $totalPages",
                                style = pageStyle,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
            )
        }
    }
}

@Composable
private fun PdfPageImage(
    pdfPath: String,
    index: Int,
) {
    var bitmap by remember(pdfPath, index) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pdfPath, index) {
        bitmap = PdfPages.renderPage(pdfPath, index)
    }
    DisposableEffect(pdfPath, index) {
        onDispose {
            bitmap?.recycle()
            bitmap = null
        }
    }
    val rendered = bitmap
    if (rendered != null) {
        Image(
            bitmap = rendered.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        Box(Modifier.fillMaxWidth().aspectRatio(PLACEHOLDER_ASPECT).background(Color.DarkGray))
    }
}
