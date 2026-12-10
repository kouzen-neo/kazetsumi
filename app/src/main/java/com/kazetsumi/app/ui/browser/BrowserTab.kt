package com.kazetsumi.app.ui.browser

import android.content.MutableContextWrapper
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import java.util.concurrent.atomic.AtomicReference

/**
 * One browser tab: its WebView and what the UI shows about it. The WebView outlives the
 * screen (it lives in [BrowserViewModel]), so its context is a wrapper that is pointed at the
 * current activity each time the tab is shown.
 */
@Stable
class BrowserTab(
    val id: Long,
    startUrl: String,
) {
    /** The address shown in the bar; follows the page as it starts loading. */
    var url by mutableStateOf(startUrl)

    /** The last page that finished loading, used for the download probe. */
    var pageUrl by mutableStateOf(startUrl)
    var title by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<PageError?>(null)
    var thumbnail by mutableStateOf<ImageBitmap?>(null)

    /** Read on WebView's background threads, so not Compose state. */
    val pageHost = AtomicReference<String?>(null)

    /** Pages that navigated away on their own; Back skips them so it cannot bounce forward again. */
    val redirectHops = mutableSetOf<String>()

    internal var webView: WebView? = null
    internal var context: MutableContextWrapper? = null

    /** Detaches the WebView from any old parent so a new screen can show it. */
    internal fun detach() {
        (webView?.parent as? ViewGroup)?.removeView(webView)
    }

    internal fun destroy() {
        detach()
        webView?.destroy()
        webView = null
        context = null
    }
}
