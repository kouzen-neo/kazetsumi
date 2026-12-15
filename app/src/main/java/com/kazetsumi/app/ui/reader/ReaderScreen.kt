package com.kazetsumi.app.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kazetsumi.app.R
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.engine.RemotePage
import com.kazetsumi.app.library.CbzPages
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.PdfPages
import com.kazetsumi.app.settings.Settings
import com.kazetsumi.app.ui.components.CenteredLoading
import com.kazetsumi.app.ui.components.ErrorBlock
import com.kazetsumi.app.ui.components.SegmentedChoice
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.errorText
import com.kazetsumi.app.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val PLACEHOLDER_ASPECT = 2f / 3f
private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 3f
private const val DOUBLE_TAP_ZOOM = 2f
private const val PRELOAD_AHEAD = 2
private const val MIN_BRIGHTNESS = 0.05f
private const val BAR_ALPHA = 0.9f

/** Share of the screen height one volume key press scrolls in webtoon mode. */
private const val VOLUME_SCROLL_FRACTION = 0.8f

/** Reader for image folders, PDFs, CBZs, and online chapters with Webtoon / Paged RTL / Paged LTR modes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    directory: String = "",
    pdfPath: String = "",
    cbzPath: String = "",
    onlineUrl: String = "",
    title: String = "",
    chapterUrl: String = "",
    mangaKey: String = "",
    onOpenChapter: ((LibraryChapter, String) -> Unit)? = null,
    onBack: () -> Unit,
) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val globalReaderMode by container.settings.readerMode.flow
        .collectAsStateWithLifecycle()
    val volumeKeys by container.settings.volumeKeys.flow
        .collectAsStateWithLifecycle()
    val keepScreenOn by container.settings.keepScreenOn.flow
        .collectAsStateWithLifecycle()
    val libraryManga by container.library.manga.collectAsStateWithLifecycle()

    var chrome by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var brightnessOverride by remember { mutableFloatStateOf(-1f) }
    var zoomScale by remember { mutableFloatStateOf(MIN_ZOOM) }
    var zoomOffset by remember { mutableStateOf(Offset.Zero) }

    // Apply keep-screen-on and optional brightness override while this screen is active.
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity, keepScreenOn, brightnessOverride) {
        val window = activity?.window
        if (window != null) {
            if (keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            window.attributes =
                window.attributes.apply {
                    screenBrightness =
                        if (brightnessOverride >= 0f) brightnessOverride else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (window != null) {
                window.attributes =
                    window.attributes.apply {
                        screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
            }
        }
    }

    val effectiveChapterUrl = chapterUrl.ifEmpty { onlineUrl }
    val libraryEntry = libraryManga.firstOrNull { it.key == mangaKey }
    val chapterLanguage =
        libraryEntry
            ?.chapters
            ?.let { list -> list.firstOrNull { it.url == effectiveChapterUrl } ?: list.firstOrNull { it.language.isNotEmpty() } }
            ?.language
            .orEmpty()
    val readerMode = ReaderModes.resolve(libraryEntry?.readerMode.orEmpty(), chapterLanguage, globalReaderMode)
    val initialPage = remember(mangaKey, effectiveChapterUrl) { container.library.lastReadPageFor(mangaKey, effectiveChapterUrl) }

    val localImages = remember(directory) { if (directory.isNotEmpty()) ChapterFiles.pages(directory) else emptyList() }
    var cbzImages by remember(cbzPath) { mutableStateOf<List<File>>(emptyList()) }
    var cbzLoading by remember(cbzPath) { mutableStateOf(cbzPath.isNotEmpty()) }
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

    LaunchedEffect(cbzPath) {
        if (cbzPath.isEmpty()) return@LaunchedEffect
        cbzLoading = true
        cbzImages =
            try {
                CbzPages.extractPages(context, cbzPath)
            } catch (_: IOException) {
                emptyList()
            }
        cbzLoading = false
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

    val filePages = if (cbzPath.isNotEmpty()) cbzImages else localImages
    val totalPages =
        when {
            pdfPath.isNotEmpty() -> pdfPageCount
            onlineUrl.isNotEmpty() -> remotePages.size
            else -> filePages.size
        }

    val isPaged = readerMode != Settings.READER_WEBTOON
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalPages.coerceAtLeast(1) })
    var restoredPosition by remember(effectiveChapterUrl, readerMode) { mutableStateOf(false) }

    // Jump to last-read page once pages finish loading.
    LaunchedEffect(totalPages, readerMode, effectiveChapterUrl) {
        if (!restoredPosition && totalPages > 0 && initialPage in 1 until totalPages) {
            restoredPosition = true
            if (isPaged) {
                pagerState.scrollToPage(initialPage)
            } else {
                listState.scrollToItem(initialPage)
            }
        }
    }

    val currentPage by remember(isPaged) {
        derivedStateOf { if (isPaged) pagerState.currentPage else listState.firstVisibleItemIndex }
    }
    val reachedEnd by remember(isPaged, totalPages) {
        derivedStateOf {
            totalPages > 0 &&
                (
                    totalPages == 1 ||
                        if (isPaged) {
                            pagerState.currentPage >= totalPages - 1
                        } else {
                            (
                                listState.layoutInfo.visibleItemsInfo
                                    .lastOrNull()
                                    ?.index ?: 0
                            ) >= totalPages - 1
                        }
                )
        }
    }

    // Persist reading position as the user reads and mark complete at the last page.
    LaunchedEffect(currentPage, effectiveChapterUrl, mangaKey) {
        if (totalPages > 0 && effectiveChapterUrl.isNotEmpty() && mangaKey.isNotEmpty()) {
            container.library.saveReadPage(effectiveChapterUrl, mangaKey, currentPage)
        }
    }
    LaunchedEffect(reachedEnd, effectiveChapterUrl, mangaKey) {
        if (reachedEnd && effectiveChapterUrl.isNotEmpty()) {
            container.library.markChapterRead(effectiveChapterUrl, mangaKey, currentPage)
        }
    }

    val onlineImageLoader =
        remember(container.httpClient) {
            ImageLoader.Builder(context).okHttpClient { container.httpClient }.build()
        }

    // Preload upcoming pages when reading online.
    LaunchedEffect(currentPage, remotePages) {
        if (remotePages.isEmpty()) return@LaunchedEffect
        val end = (currentPage + PRELOAD_AHEAD).coerceAtMost(remotePages.lastIndex)
        for (i in (currentPage + 1)..end) {
            val page = remotePages[i]
            val req =
                ImageRequest
                    .Builder(context)
                    .data(page.url)
                    .apply { page.headers.forEach { (k, v) -> addHeader(k, v) } }
                    .build()
            onlineImageLoader.enqueue(req)
        }
    }

    // Adjacent chapters in Library (chapters are stored newest-first, so index + 1 is previous, index - 1 is next).
    val siblings =
        remember(libraryManga, mangaKey, effectiveChapterUrl) {
            val chapters = libraryManga.firstOrNull { it.key == mangaKey }?.chapters.orEmpty()
            val idx = chapters.indexOfFirst { it.url == effectiveChapterUrl }
            if (idx < 0) {
                null to null
            } else {
                chapters.getOrNull(idx + 1) to chapters.getOrNull(idx - 1)
            }
        }
    val previousChapter = siblings.first
    val nextChapter = siblings.second

    // Show the controls at the last page so the next chapter is one tap away.
    LaunchedEffect(reachedEnd, nextChapter) {
        if (reachedEnd && nextChapter != null && onOpenChapter != null) chrome = true
    }

    // Volume keys turn pages while the setting is on; webtoon mode scrolls most of a screen.
    DisposableEffect(volumeKeys, isPaged, totalPages) {
        val turnPage: (Int) -> Unit = { step ->
            scope.launch {
                if (isPaged) {
                    pagerState.animateScrollToPage((pagerState.currentPage + step).coerceIn(0, totalPages - 1))
                } else {
                    listState.animateScrollBy(step * listState.layoutInfo.viewportSize.height * VOLUME_SCROLL_FRACTION)
                }
            }
        }
        VolumeKeys.handler = if (volumeKeys && totalPages > 0) turnPage else null
        onDispose { VolumeKeys.handler = null }
    }

    val gestureModifier =
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { chrome = !chrome },
                    onDoubleTap = {
                        if (zoomScale > MIN_ZOOM) {
                            zoomScale = MIN_ZOOM
                            zoomOffset = Offset.Zero
                        } else {
                            zoomScale = DOUBLE_TAP_ZOOM
                        }
                    },
                )
            }.pointerInput(zoomScale) {
                if (zoomScale > MIN_ZOOM) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (zoomScale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                        zoomScale = nextScale
                        zoomOffset = if (nextScale <= MIN_ZOOM) Offset.Zero else zoomOffset + pan
                    }
                }
            }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(gestureModifier),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = zoomOffset.x
                    translationY = zoomOffset.y
                },
        ) {
            when {
                (onlineUrl.isNotEmpty() && onlineLoading) || cbzLoading -> CenteredLoading()
                onlineUrl.isNotEmpty() && onlineFailure != null ->
                    Box(Modifier.fillMaxSize().padding(Dimens.SpaceL), contentAlignment = Alignment.Center) {
                        ErrorBlock(errorText(onlineFailure!!), onRetry = { reloadToken++ })
                    }
                totalPages == 0 ->
                    Box(Modifier.fillMaxSize().padding(Dimens.SpaceL), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.reader_empty), color = Color.White)
                    }
                isPaged ->
                    HorizontalPager(
                        state = pagerState,
                        reverseLayout = readerMode == Settings.READER_PAGED_RTL,
                        modifier = Modifier.fillMaxSize(),
                    ) { index ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ReaderPageItem(
                                index = index,
                                pdfPath = pdfPath,
                                filePages = filePages,
                                remotePages = remotePages,
                                imageLoader = onlineImageLoader,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                pdfPath.isNotEmpty() ->
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(pdfPageCount, key = { it }) { index ->
                            PdfPageImage(pdfPath, index, ContentScale.FillWidth, Modifier.fillMaxWidth())
                        }
                    }
                onlineUrl.isNotEmpty() ->
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(remotePages, key = { "${it.page}-${it.url}" }) { page ->
                            RemotePageImage(page, onlineImageLoader, ContentScale.FillWidth, Modifier.fillMaxWidth())
                        }
                    }
                else ->
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(filePages, key = { it.path }) { page ->
                            AsyncImage(
                                model = page,
                                contentDescription = null,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
            }
        }

        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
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
                            Text("${(currentPage + 1).coerceAtMost(totalPages)} / $totalPages", style = pageStyle)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Rounded.Tune, stringResource(R.string.reader_settings))
                    }
                },
            )
        }

        if (totalPages > 1 || previousChapter != null || nextChapter != null) {
            AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = BAR_ALPHA),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                        if (reachedEnd && nextChapter != null && onOpenChapter != null) {
                            FilledTonalButton(
                                onClick = { onOpenChapter(nextChapter, mangaKey) },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.SpaceM, vertical = Dimens.SpaceXs),
                            ) {
                                Text(
                                    stringResource(R.string.reader_next_chapter_named, nextChapter.label),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.width(Dimens.SpaceS))
                                Icon(Icons.AutoMirrored.Rounded.NavigateNext, null)
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = Dimens.SpaceS, vertical = Dimens.SpaceXs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
                        ) {
                            if (onOpenChapter != null && (previousChapter != null || nextChapter != null)) {
                                IconButton(
                                    onClick = { previousChapter?.let { onOpenChapter(it, mangaKey) } },
                                    enabled = previousChapter != null,
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.NavigateBefore, stringResource(R.string.reader_previous_chapter))
                                }
                            }
                            if (totalPages > 1) {
                                Slider(
                                    value = currentPage.coerceIn(0, totalPages - 1).toFloat(),
                                    onValueChange = { target ->
                                        val idx = target.toInt().coerceIn(0, totalPages - 1)
                                        scope.launch {
                                            if (isPaged) pagerState.scrollToPage(idx) else listState.scrollToItem(idx)
                                        }
                                    },
                                    valueRange = 0f..(totalPages - 1).toFloat(),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (onOpenChapter != null && (previousChapter != null || nextChapter != null)) {
                                IconButton(
                                    onClick = { nextChapter?.let { onOpenChapter(it, mangaKey) } },
                                    enabled = nextChapter != null,
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.NavigateNext, stringResource(R.string.reader_next_chapter))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        ReaderSettingsSheet(
            mode = readerMode,
            perManga = libraryEntry != null,
            onModeChange = { mode ->
                zoomScale = MIN_ZOOM
                zoomOffset = Offset.Zero
                if (libraryEntry != null) {
                    container.appScope.launch { container.library.setReaderMode(libraryEntry.key, mode) }
                } else {
                    container.settings.readerMode.set(mode)
                }
            },
            volumeKeys = volumeKeys,
            onVolumeKeysChange = container.settings.volumeKeys::set,
            keepScreenOn = keepScreenOn,
            onKeepScreenOnChange = container.settings.keepScreenOn::set,
            brightness = brightnessOverride,
            onBrightnessChange = { brightnessOverride = it },
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun ReaderPageItem(
    index: Int,
    pdfPath: String,
    filePages: List<File>,
    remotePages: List<RemotePage>,
    imageLoader: ImageLoader,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
) {
    when {
        pdfPath.isNotEmpty() -> PdfPageImage(pdfPath, index, contentScale, modifier)
        remotePages.isNotEmpty() ->
            remotePages.getOrNull(index)?.let { page ->
                RemotePageImage(page, imageLoader, contentScale, modifier)
            }
        else ->
            filePages.getOrNull(index)?.let { file ->
                AsyncImage(model = file, contentDescription = null, contentScale = contentScale, modifier = modifier)
            }
    }
}

@Composable
private fun RemotePageImage(
    page: RemotePage,
    imageLoader: ImageLoader,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val request =
        remember(page) {
            ImageRequest
                .Builder(context)
                .data(page.url)
                .apply { page.headers.forEach { (k, v) -> addHeader(k, v) } }
                .crossfade(true)
                .build()
        }
    AsyncImage(model = request, imageLoader = imageLoader, contentDescription = null, contentScale = contentScale, modifier = modifier)
}

@Composable
private fun PdfPageImage(
    pdfPath: String,
    index: Int,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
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
        Image(bitmap = rendered.asImageBitmap(), contentDescription = null, contentScale = contentScale, modifier = modifier)
    } else {
        Box(Modifier.fillMaxWidth().aspectRatio(PLACEHOLDER_ASPECT).background(Color.DarkGray))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSettingsSheet(
    mode: String,
    perManga: Boolean,
    onModeChange: (String) -> Unit,
    volumeKeys: Boolean,
    onVolumeKeysChange: (Boolean) -> Unit,
    keepScreenOn: Boolean,
    onKeepScreenOnChange: (Boolean) -> Unit,
    brightness: Float,
    onBrightnessChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val modes =
        listOf(
            Settings.READER_WEBTOON to stringResource(R.string.reader_mode_webtoon),
            Settings.READER_PAGED_RTL to stringResource(R.string.reader_mode_rtl),
            Settings.READER_PAGED_LTR to stringResource(R.string.reader_mode_ltr),
        )
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.ScreenMargin).padding(bottom = Dimens.SpaceXl),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            Text(stringResource(R.string.reader_settings), style = MaterialTheme.typography.titleLarge)
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                Text(stringResource(R.string.reader_mode_title), style = MaterialTheme.typography.titleSmall)
                SegmentedChoice(modes, mode, onModeChange)
                if (perManga) {
                    Text(
                        stringResource(R.string.reader_mode_per_manga),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.reader_volume_keys), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = volumeKeys, onCheckedChange = onVolumeKeysChange)
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.reader_keep_screen_on), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = keepScreenOn, onCheckedChange = onKeepScreenOnChange)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                        Icon(Icons.Rounded.Brightness6, null)
                        Text(stringResource(R.string.reader_brightness), style = MaterialTheme.typography.bodyLarge)
                    }
                    if (brightness >= 0f) {
                        TextButton(onClick = { onBrightnessChange(-1f) }) { Text(stringResource(R.string.reader_brightness_auto)) }
                    }
                }
                Slider(
                    value = if (brightness >= 0f) brightness else 0.5f,
                    onValueChange = { onBrightnessChange(it.coerceIn(MIN_BRIGHTNESS, 1f)) },
                    valueRange = MIN_BRIGHTNESS..1f,
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
