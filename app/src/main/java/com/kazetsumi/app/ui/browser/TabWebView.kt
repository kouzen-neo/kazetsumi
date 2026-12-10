package com.kazetsumi.app.ui.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Message
import android.util.Log
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.net.toUri
import com.google.gson.Gson
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.browser.AdBlocker
import com.kazetsumi.app.browser.RedirectGuard

/** Puts the hiding CSS (a JSON string, %s) into one style element, replacing earlier contents. */
private const val HIDE_SCRIPT =
    "(function(css){var s=document.getElementById('kazetsumi-adblock');" +
        "if(!s){s=document.createElement('style');s.id='kazetsumi-adblock';" +
        "(document.head||document.documentElement).appendChild(s);}s.textContent=css;})(%s);"
private const val TAG = "Browser"

/** Builds a tab's WebView: ad blocking, the redirect guard, automatic DoH rerouting and error capture. */
internal object TabWebView {
    @SuppressLint("SetJavaScriptEnabled")
    fun create(
        context: Context,
        tab: BrowserTab,
        container: AppContainer,
        browser: BrowserViewModel,
    ): WebView =
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            // Ads open new windows (window.open on the first tap). With multiple windows on, those
            // requests reach onCreateWindow and are dropped there; with it off, WebView would load
            // the ad in place of the page.
            settings.setSupportMultipleWindows(true)
            settings.javaScriptCanOpenWindowsAutomatically = false
            webChromeClient = ChromeClient(tab, container, browser)
            webViewClient = Client(tab, container, browser)
        }

    private class ChromeClient(
        private val tab: BrowserTab,
        private val container: AppContainer,
        private val browser: BrowserViewModel,
    ) : WebChromeClient() {
        override fun onProgressChanged(
            view: WebView,
            newProgress: Int,
        ) {
            tab.progress = newProgress
        }

        override fun onReceivedTitle(
            view: WebView,
            title: String?,
        ) {
            tab.title = title.orEmpty()
        }

        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?,
        ): Boolean {
            // A tapped target="_blank" link opens in a new tab, like Chrome; anything else is a pop-up.
            val hit = view.hitTestResult
            val link = hit.extra?.takeIf { isUserGesture && hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE }
            val blockAds = container.settings.blockAds.value
            if (link != null && !(blockAds && container.adFilters.isBlocked(link.toUri(), null))) {
                browser.open(link)
            } else {
                Log.d(TAG, "Blocked a pop-up window")
            }
            return false
        }
    }

    private class Client(
        private val tab: BrowserTab,
        private val container: AppContainer,
        private val browser: BrowserViewModel,
    ) : WebViewClient() {
        private val settings get() = container.settings

        override fun shouldInterceptRequest(
            view: WebView,
            request: WebResourceRequest,
        ): WebResourceResponse? =
            when {
                settings.blockAds.value && container.adFilters.isBlocked(request.url, tab.pageHost.get()) -> AdBlocker.emptyResponse()
                settings.browserDoh.value && container.dohWeb.isRerouted(request.url.host) -> container.dohWeb.fetch(request)
                else -> null
            }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError,
        ) {
            val host = request.url.host ?: return
            val blocking = error.errorCode in PageError.BLOCKING_CODES
            // A host that fails normally is tried once more through DoH before the error shows.
            val rerouted = blocking && settings.browserDoh.value && container.dohWeb.reroute(host)
            if (!request.isForMainFrame) return
            Log.d(TAG, "Page failed: ${error.errorCode} ${error.description}")
            if (rerouted) {
                view.loadUrl(request.url.toString())
            } else {
                tab.error = PageError(host, error.errorCode, error.description.toString(), triedDoh = container.dohWeb.isRerouted(host))
            }
        }

        override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
        ): Boolean {
            if (request.url.scheme !in setOf("http", "https")) return true
            if (!request.isForMainFrame || !settings.blockAds.value) return false
            val target = request.url.host ?: return false
            val current = tab.pageHost.get()
            val hit = view.hitTestResult
            val tappedLinkHost =
                hit.extra
                    ?.takeIf { request.hasGesture() && !request.isRedirect && hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE }
                    ?.let { it.toUri().host }
            val blocked =
                container.adFilters.isBlocked(request.url, current) ||
                    !RedirectGuard.allows(target, current, tappedLinkHost)
            if (blocked) {
                Log.d(TAG, "Blocked a redirect to $target")
                browser.heldBack = request.url.toString()
            } else if (!request.hasGesture() && !request.isRedirect) {
                // The page moved itself; going back to it would only move forward again.
                view.url?.let { tab.redirectHops += it }
            }
            return blocked
        }

        override fun onPageStarted(
            view: WebView,
            url: String,
            favicon: Bitmap?,
        ) {
            tab.loading = true
            tab.error = null
            tab.url = url
            tab.pageHost.set(url.toUri().host)
            hideAds(view, url)
        }

        override fun onPageCommitVisible(
            view: WebView,
            url: String,
        ) {
            hideAds(view, url)
        }

        /**
         * Also called when a single-page site changes the address without loading a page
         * (history.pushState); without this the Download button would wait for a reload.
         */
        override fun doUpdateVisitedHistory(
            view: WebView,
            url: String,
            isReload: Boolean,
        ) {
            tab.url = url
            if (!tab.loading) tab.pageUrl = url
        }

        override fun onPageFinished(
            view: WebView,
            url: String,
        ) {
            tab.loading = false
            tab.url = url
            tab.pageUrl = url
            hideAds(view, url)
        }

        /** Adds (or refreshes) a style sheet hiding the page's ad elements. */
        private fun hideAds(
            view: WebView,
            url: String,
        ) {
            if (!settings.blockAds.value) return
            val host = url.toUri().host ?: return
            val css = container.adFilters.hidingCss(host)
            if (css.isEmpty()) return
            view.evaluateJavascript(HIDE_SCRIPT.format(Gson().toJson(css)), null)
        }
    }
}

/** How many history steps Back goes, skipping pages that redirected on their own; null at the start. */
internal fun backSteps(
    view: WebView,
    redirectHops: Set<String>,
): Int? {
    val history = view.copyBackForwardList()
    var index = history.currentIndex - 1
    while (index >= 0 && history.getItemAtIndex(index).url in redirectHops) index--
    return if (index < 0) null else history.currentIndex - index
}
