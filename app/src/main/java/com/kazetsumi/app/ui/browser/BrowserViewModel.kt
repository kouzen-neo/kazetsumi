package com.kazetsumi.app.ui.browser

import android.content.Context
import android.content.MutableContextWrapper
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.kazetsumi.app.AppContainer

/**
 * The browser's tabs. Kept in a ViewModel so tabs (and their pages) survive a trip to the
 * download screen and back.
 */
class BrowserViewModel(
    private val container: AppContainer,
    startUrl: String,
) : ViewModel() {
    val tabs = mutableStateListOf<BrowserTab>()
    var currentId by mutableLongStateOf(NO_TAB)
        private set

    /** A cross-site navigation the redirect guard held back, offered in a snackbar. */
    var heldBack by mutableStateOf<String?>(null)

    private var nextId = 0L

    val current: BrowserTab? get() = tabs.firstOrNull { it.id == currentId }

    init {
        open(startUrl)
    }

    fun open(url: String): BrowserTab {
        val tab = BrowserTab(nextId++, url)
        tabs += tab
        currentId = tab.id
        return tab
    }

    fun select(tab: BrowserTab) {
        currentId = tab.id
    }

    /** Closes [tab]; the last tab is replaced by an empty one so the browser is never blank. */
    fun close(tab: BrowserTab) {
        val index = tabs.indexOf(tab)
        tab.destroy()
        tabs.remove(tab)
        when {
            tabs.isEmpty() -> open("")
            tab.id == currentId -> currentId = tabs[(index - 1).coerceAtLeast(0)].id
        }
    }

    /** The tab's WebView, created on first use and re-pointed at [context] afterwards. */
    fun webViewFor(
        tab: BrowserTab,
        context: Context,
    ): WebView {
        val existing = tab.webView
        if (existing != null) {
            tab.context?.baseContext = context
            tab.detach()
            return existing
        }
        val wrapper = MutableContextWrapper(context)
        val view = TabWebView.create(wrapper, tab, container, this)
        tab.context = wrapper
        tab.webView = view
        if (tab.url.isNotEmpty()) view.loadUrl(tab.url)
        return view
    }

    override fun onCleared() {
        tabs.forEach { it.destroy() }
    }

    private companion object {
        const val NO_TAB = -1L
    }
}
