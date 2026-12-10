package com.kazetsumi.app.ui.browser

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.scale
import androidx.core.net.toUri
import androidx.core.view.drawToBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.browser.DownloadUrl
import com.kazetsumi.app.sites.SiteCatalog
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.appViewModel
import kotlinx.coroutines.delay

private const val PROBE_DELAY_MS = 600L
private const val SEARCH_URL = "https://duckduckgo.com/?q="

/** Tab snapshots are kept at a third of the screen size. */
private const val THUMBNAIL_SCALE = 3

/**
 * In-app browser with tabs for every site without a native source. When gallery-dl supports
 * the current page a Download button appears; cookies (logins, Cloudflare) go to the engine.
 */
@Composable
fun BrowserScreen(
    startUrl: String,
    onBack: () -> Unit,
    onDownload: (String) -> Unit,
    onSupportedSites: () -> Unit,
    /** A site picked on the Supported sites screen, opened in the current tab; then [onPickedOpened]. */
    pickedUrl: String = "",
    onPickedOpened: () -> Unit = {},
) {
    val container = appContainer()
    val browser = appViewModel { BrowserViewModel(it, startUrl) }
    val tab = browser.current ?: return
    val webView = remember(tab.id) { mutableStateOf<WebView?>(null) }
    var showTabs by remember { mutableStateOf(false) }
    // The address gallery-dl takes for this page (maybe its desktop twin); empty when none.
    var downloadUrl by remember(tab.id) { mutableStateOf("") }
    val blockAds by container.settings.blockAds.flow
        .collectAsStateWithLifecycle()
    val browserDoh by container.settings.browserDoh.flow
        .collectAsStateWithLifecycle()
    val addressFocus = remember { FocusRequester() }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(blockAds) { if (blockAds) container.adFilters.ensureLoaded() }
    LaunchedEffect(tab.id, tab.pageUrl) {
        downloadUrl = ""
        if (!tab.pageUrl.startsWith("http")) return@LaunchedEffect
        delay(PROBE_DELAY_MS) // pages often redirect right after loading
        container.cookies.capture(tab.pageUrl)
        downloadUrl =
            DownloadUrl.candidates(tab.pageUrl).firstOrNull { container.engine.probe(it, container.engineOptions()).supported }.orEmpty()
    }

    fun newTab() {
        if (!showTabs) tab.thumbnail = snapshot(webView.value)
        showTabs = false
        browser.open("")
    }
    val actions =
        BrowserActions(
            onExit = onBack,
            onGo = { input -> webView.value?.loadUrl(toUrl(input)) },
            onBack = { webView.value?.let { view -> backSteps(view, tab.redirectHops)?.let { view.goBackOrForward(-it) } } },
            onForward = { webView.value?.goForward() },
            onReload = { reload(webView.value, tab, container.dohWeb::forget) },
            onStop = { webView.value?.stopLoading() },
            onNewTab = ::newTab,
            onShowTabs = {
                tab.thumbnail = snapshot(webView.value)
                showTabs = true
            },
            onSupportedSites = onSupportedSites,
        )
    val showAdult by container.settings.showAdult.flow
        .collectAsStateWithLifecycle()
    val sites by container.sites.sites.collectAsStateWithLifecycle()
    val pack by container.packs.pack.collectAsStateWithLifecycle()
    // The engine lists its sites once per app run; the start page count and suggestions use it.
    LaunchedEffect(Unit) { container.sites.load() }
    LaunchedEffect(pickedUrl, webView.value) {
        val view = webView.value ?: return@LaunchedEffect
        if (pickedUrl.isEmpty()) return@LaunchedEffect
        view.loadUrl(toUrl(pickedUrl))
        onPickedOpened()
    }

    BackHandler {
        val view = webView.value
        val steps = view?.let { backSteps(it, tab.redirectHops) }
        when {
            showTabs -> showTabs = false
            view != null && steps != null -> view.goBackOrForward(-steps)
            else -> onBack()
        }
    }
    HeldBackSnackbar(browser, snackbar, webView.value)

    if (showTabs) {
        TabSwitcher(
            tabs = browser.tabs,
            currentId = browser.currentId,
            onSelect = {
                browser.select(it)
                showTabs = false
            },
            onClose = browser::close,
            onNewTab = ::newTab,
            onDismiss = { showTabs = false },
        )
        return
    }
    LaunchedEffect(tab.id) { if (tab.url.isEmpty()) addressFocus.requestFocus() }

    val canGoBack = remember(tab.url, tab.loading) { webView.value?.canGoBack() == true }
    val canGoForward = remember(tab.url, tab.loading) { webView.value?.canGoForward() == true }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            BrowserToolbar(
                tab = tab,
                tabCount = browser.tabs.size,
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                browserDoh = container.settings.browserDoh,
                blockAds = container.settings.blockAds,
                addressFocus = addressFocus,
                actions = actions,
                suggest = { container.sites.suggest(it, showAdult) },
            )
        },
        floatingActionButton = {
            AnimatedVisibility(downloadUrl.isNotEmpty(), enter = scaleIn(), exit = scaleOut()) {
                ExtendedFloatingActionButton(
                    onClick = { onDownload(downloadUrl) },
                    icon = { Icon(Icons.Rounded.Download, null) },
                    text = { Text(stringResource(R.string.browser_download)) },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            key(tab.id) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context -> browser.webViewFor(tab, context).also { webView.value = it } },
                    onRelease = { tab.detach() },
                )
            }
            tab.error?.let { error ->
                BrowserError(
                    error = error,
                    browserDoh = browserDoh,
                    onUseDoh = {
                        container.settings.browserDoh.set(true)
                        container.dohWeb.reroute(error.host)
                        reload(webView.value, tab) {}
                    },
                    onRetry = { reload(webView.value, tab, container.dohWeb::forget) },
                )
            }
            if (tab.url.isEmpty()) {
                BrowserStartPage(
                    startSites = pack?.startSites.orEmpty(),
                    siteCount = sites.count { SiteCatalog.isManga(it) && (showAdult || !SiteCatalog.isAdult(it)) },
                    onOpen = actions.onGo,
                    onAllSites = onSupportedSites,
                    modifier = Modifier.background(MaterialTheme.colorScheme.background),
                )
            }
        }
    }
}

/** Offers the navigation the redirect guard held back. */
@Composable
private fun HeldBackSnackbar(
    browser: BrowserViewModel,
    snackbar: SnackbarHostState,
    webView: WebView?,
) {
    val blockedMessage = stringResource(R.string.browser_redirect_blocked)
    val openAnyway = stringResource(R.string.browser_open_anyway)
    LaunchedEffect(browser.heldBack) {
        val url = browser.heldBack ?: return@LaunchedEffect
        val result =
            snackbar.showSnackbar(
                blockedMessage.format(url.toUri().host.orEmpty()),
                openAnyway,
                duration = SnackbarDuration.Short,
            )
        if (result == SnackbarResult.ActionPerformed) webView?.loadUrl(url)
        browser.heldBack = null
    }
}

/**
 * Reloads the tab. A failed page is loaded again by its address (WebView's own reload would
 * repeat the error page); [forget] lets a rerouted host try the normal path first, which is
 * what a retry after turning on a VPN needs.
 */
private fun reload(
    view: WebView?,
    tab: BrowserTab,
    forget: (String) -> Unit,
) {
    view ?: return
    val error = tab.error
    if (error == null) {
        view.reload()
        return
    }
    forget(error.host)
    tab.error = null
    view.loadUrl(tab.url)
}

private fun snapshot(view: WebView?) =
    view
        ?.takeIf { it.width > 0 && it.height > 0 }
        ?.drawToBitmap(Bitmap.Config.RGB_565)
        ?.let { it.scale(it.width / THUMBNAIL_SCALE, it.height / THUMBNAIL_SCALE) }
        ?.asImageBitmap()

/** A typed address becomes a URL; anything else becomes a web search. */
private fun toUrl(input: String): String {
    val text = input.trim()
    return when {
        text.startsWith("http://") || text.startsWith("https://") -> text
        text.contains('.') && !text.contains(' ') -> "https://$text"
        else -> SEARCH_URL + Uri.encode(text)
    }
}
