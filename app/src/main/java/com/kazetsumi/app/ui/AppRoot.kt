package com.kazetsumi.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kazetsumi.app.R
import com.kazetsumi.app.Shortcuts
import com.kazetsumi.app.ui.browse.BrowseScreen
import com.kazetsumi.app.ui.browse.GlobalSearchScreen
import com.kazetsumi.app.ui.browser.BrowserScreen
import com.kazetsumi.app.ui.components.AppMessages
import com.kazetsumi.app.ui.components.FloatingNavBar
import com.kazetsumi.app.ui.components.IconMotion
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.NavItem
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.downloads.DownloadsScreen
import com.kazetsumi.app.ui.library.LibraryScreen
import com.kazetsumi.app.ui.manga.MangaScreen
import com.kazetsumi.app.ui.manga.MangaTarget
import com.kazetsumi.app.ui.more.MoreScreen
import com.kazetsumi.app.ui.more.MoreSection
import com.kazetsumi.app.ui.more.MoreSectionScreen
import com.kazetsumi.app.ui.more.SupportedSitesScreen
import com.kazetsumi.app.ui.reader.ReaderScreen
import com.kazetsumi.app.ui.theme.Dimens
import com.kazetsumi.app.ui.updates.UpdatesScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.StateFlow

/** Tabs with the floating bar, plus the detail screens on top of them. */
@Composable
fun AppRoot(
    sharedUrl: StateFlow<String?>,
    onSharedUrlHandled: () -> Unit,
    shortcut: StateFlow<String?>,
    onShortcutHandled: () -> Unit,
) {
    val nav = rememberNavController()
    val hazeState = rememberHazeState()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val tabIndex = Routes.TABS.indexOf(route)
    val container = appContainer()
    val downloadsFlow = remember { container.scheduler.items() }
    val downloads by downloadsFlow.collectAsStateWithLifecycle(emptyList())
    val activeDownloads = downloads.count { it.state.active }
    var showAddLink by remember { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }
    val messages = remember(snackbars) { AppMessages(snackbars, container.appScope) }

    val pendingShortcut by shortcut.collectAsStateWithLifecycle()
    LaunchedEffect(pendingShortcut) {
        when (pendingShortcut) {
            Shortcuts.LIBRARY -> nav.navigateToTab(Routes.LIBRARY)
            Shortcuts.DOWNLOADS -> nav.navigateToTab(Routes.DOWNLOADS)
            Shortcuts.ADD_LINK -> showAddLink = true
            null -> return@LaunchedEffect
            else -> Unit
        }
        onShortcutHandled()
    }

    val pending by sharedUrl.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        pending?.let {
            nav.navigate(Routes.chapters(it))
            onSharedUrlHandled()
        }
    }

    CompositionLocalProvider(LocalAppMessages provides messages) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().hazeSource(hazeState)) { AppNavHost(nav) }
                AnimatedVisibility(
                    visible = tabIndex >= 0,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        if (route == Routes.LIBRARY || route == Routes.DOWNLOADS) {
                            FloatingActionButton(
                                onClick = { showAddLink = true },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(end = Dimens.NavBarSideMargin),
                            ) { Icon(Icons.Rounded.AddLink, stringResource(R.string.add_link)) }
                        }
                        FloatingNavBar(
                            items = navItems(activeDownloads),
                            selectedIndex = tabIndex.coerceAtLeast(0),
                            onSelect = { nav.navigateToTab(Routes.TABS[it]) },
                            hazeState = hazeState,
                        )
                    }
                }
                // Messages sit above the floating bar on the tabs and above the system bar elsewhere.
                SnackbarHost(
                    snackbars,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (tabIndex >= 0) Dimens.NavBarClearance - Dimens.SpaceL else Dimens.SpaceL),
                )
            }
        }
    }
    if (showAddLink) {
        AddLinkDialog(
            onDismiss = { showAddLink = false },
            onOpen = { url ->
                showAddLink = false
                nav.navigate(Routes.chapters(url))
            },
        )
    }
}

@Composable
private fun navItems(activeDownloads: Int) =
    listOf(
        NavItem(
            stringResource(R.string.tab_library),
            Icons.Outlined.CollectionsBookmark,
            Icons.Rounded.CollectionsBookmark,
            IconMotion.Tilt,
        ),
        NavItem(stringResource(R.string.tab_browse), Icons.Outlined.Explore, Icons.Rounded.Explore, IconMotion.Turn),
        NavItem(stringResource(R.string.tab_downloads), Icons.Outlined.Download, Icons.Rounded.Download, IconMotion.Drop, activeDownloads),
        NavItem(stringResource(R.string.tab_more), Icons.Outlined.MoreHoriz, Icons.Rounded.MoreHoriz, IconMotion.Bounce),
    )

private fun NavHostController.navigateToTab(route: String) =
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

@Composable
private fun AppNavHost(nav: NavHostController) {
    val container = appContainer()
    val back: () -> Unit = { nav.popBackStack() }
    val openLibraryChapter: (com.kazetsumi.app.library.LibraryChapter, String) -> Unit = { chapter, mangaKey ->
        val route =
            when {
                chapter.isPdf ->
                    Routes.reader(pdfPath = chapter.pdfPath, title = chapter.label, chapterUrl = chapter.url, mangaKey = mangaKey)
                chapter.isCbz ->
                    Routes.reader(cbzPath = chapter.cbzPath, title = chapter.label, chapterUrl = chapter.url, mangaKey = mangaKey)
                else ->
                    Routes.reader(directory = chapter.directory, title = chapter.label, chapterUrl = chapter.url, mangaKey = mangaKey)
            }
        nav.navigate(route) {
            if (nav.currentDestination?.route == Routes.READER) popUpTo(Routes.READER) { inclusive = true }
        }
    }
    val openChapterReader: (chapterUrl: String, label: String, mangaKey: String) -> Unit = { chapterUrl, label, mangaKey ->
        val local = container.library.findChapter(chapterUrl)
        val route =
            when {
                local != null && local.isPdf ->
                    Routes.reader(pdfPath = local.pdfPath, title = label, chapterUrl = chapterUrl, mangaKey = mangaKey)
                local != null && local.isCbz ->
                    Routes.reader(cbzPath = local.cbzPath, title = label, chapterUrl = chapterUrl, mangaKey = mangaKey)
                local != null && local.directory.isNotEmpty() ->
                    Routes.reader(directory = local.directory, title = label, chapterUrl = chapterUrl, mangaKey = mangaKey)
                else -> Routes.reader(onlineUrl = chapterUrl, title = label, chapterUrl = chapterUrl, mangaKey = mangaKey)
            }
        nav.navigate(route)
    }
    val mangaScreen: @Composable (MangaTarget) -> Unit = { target ->
        MangaScreen(target, onBack = back, onOpenBrowser = { nav.navigate(Routes.browser(it)) }, onReadChapter = openChapterReader)
    }
    NavHost(nav, startDestination = Routes.LIBRARY) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                onOpen = { nav.navigate(Routes.libraryDetail(it)) },
                onBrowse = { nav.navigateToTab(Routes.BROWSE) },
                onUpdates = { nav.navigate(Routes.UPDATES) },
            )
        }
        composable(Routes.BROWSE) {
            BrowseScreen(
                onOpenManga = { source, id -> nav.navigate(Routes.manga(source, id)) },
                onOpenBrowser = { nav.navigate(Routes.browser()) },
                onSearchAll = { nav.navigate(Routes.searchAll(it)) },
            )
        }
        composable(Routes.SEARCH_ALL, arguments = listOf(stringArg(Routes.ARG_QUERY))) { entry ->
            GlobalSearchScreen(
                initialQuery = entry.argument(Routes.ARG_QUERY),
                onBack = back,
                onOpenManga = { source, id -> nav.navigate(Routes.manga(source, id)) },
            )
        }
        composable(Routes.DOWNLOADS) { DownloadsScreen() }
        composable(Routes.UPDATES) {
            UpdatesScreen(
                onBack = back,
                onOpenManga = { nav.navigate(Routes.libraryDetail(it)) },
                onReadChapter = openChapterReader,
            )
        }
        composable(Routes.MORE) {
            MoreScreen(
                onUpdates = { nav.navigate(Routes.UPDATES) },
                onSupportedSites = { nav.navigate(Routes.SITES) },
                onSection = { nav.navigate(Routes.moreSection(it.name)) },
            )
        }
        composable(Routes.MORE_SECTION, arguments = listOf(navArgument(Routes.ARG_SECTION) { type = NavType.StringType })) { entry ->
            MoreSectionScreen(MoreSection.valueOf(entry.argument(Routes.ARG_SECTION)), onBack = back)
        }
        composable(Routes.SITES) { SupportedSitesScreen(onBack = back, onOpen = { nav.navigate(Routes.browser(it)) }) }
        composable(Routes.SITES_PICK) {
            SupportedSitesScreen(onBack = back, onOpen = { url ->
                nav.previousBackStackEntry?.savedStateHandle?.set(Routes.PICKED_URL, url)
                nav.popBackStack()
            })
        }
        composable(
            Routes.MANGA,
            arguments =
                listOf(
                    navArgument(Routes.ARG_SOURCE) { type = NavType.StringType },
                    navArgument(Routes.ARG_ID) { type = NavType.StringType },
                ),
        ) { entry ->
            mangaScreen(MangaTarget.Source(entry.argument(Routes.ARG_SOURCE), entry.argument(Routes.ARG_ID)))
        }
        composable(Routes.CHAPTERS, arguments = listOf(stringArg(Routes.ARG_URL))) { entry ->
            mangaScreen(MangaTarget.Link(entry.argument(Routes.ARG_URL)))
        }
        composable(Routes.BROWSER, arguments = listOf(stringArg(Routes.ARG_URL))) { entry ->
            val picked by entry.savedStateHandle.getStateFlow(Routes.PICKED_URL, "").collectAsStateWithLifecycle()
            BrowserScreen(
                startUrl = entry.argument(Routes.ARG_URL),
                onBack = back,
                onDownload = { nav.navigate(Routes.chapters(it)) },
                onSupportedSites = { nav.navigate(Routes.SITES_PICK) },
                pickedUrl = picked,
                onPickedOpened = { entry.savedStateHandle[Routes.PICKED_URL] = "" },
            )
        }
        composable(Routes.LIBRARY_DETAIL, arguments = listOf(navArgument(Routes.ARG_KEY) { type = NavType.StringType })) { entry ->
            mangaScreen(MangaTarget.Saved(entry.argument(Routes.ARG_KEY)))
        }
        composable(
            Routes.READER,
            arguments =
                listOf(
                    stringArg(Routes.ARG_DIR),
                    stringArg(Routes.ARG_PDF),
                    stringArg(Routes.ARG_CBZ),
                    stringArg(Routes.ARG_URL),
                    stringArg(Routes.ARG_TITLE),
                    stringArg(Routes.ARG_CHAPTER_URL),
                    stringArg(Routes.ARG_MANGA_KEY),
                ),
        ) { entry ->
            ReaderScreen(
                directory = entry.argument(Routes.ARG_DIR),
                pdfPath = entry.argument(Routes.ARG_PDF),
                cbzPath = entry.argument(Routes.ARG_CBZ),
                onlineUrl = entry.argument(Routes.ARG_URL),
                title = entry.argument(Routes.ARG_TITLE),
                chapterUrl = entry.argument(Routes.ARG_CHAPTER_URL),
                mangaKey = entry.argument(Routes.ARG_MANGA_KEY),
                onOpenChapter = openLibraryChapter,
                onBack = back,
            )
        }
    }
}

private fun NavBackStackEntry.argument(name: String): String = arguments?.getString(name).orEmpty()

private fun stringArg(name: String) =
    navArgument(name) {
        type = NavType.StringType
        defaultValue = ""
    }
