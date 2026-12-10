package com.kazetsumi.app.ui

import android.net.Uri

/** Navigation routes. Arguments that may contain slashes are URL-encoded. */
object Routes {
    const val LIBRARY = "library"
    const val BROWSE = "browse"
    const val DOWNLOADS = "downloads"
    const val MORE = "more"
    const val SITES = "sites"

    /** Supported sites opened from the browser: picking one returns it in [PICKED_URL]. */
    const val SITES_PICK = "sites/pick"
    const val PICKED_URL = "picked_url"

    const val ARG_ID = "id"
    const val ARG_URL = "url"
    const val ARG_KEY = "key"
    const val ARG_DIR = "dir"

    const val ARG_SOURCE = "source"
    const val MANGA = "manga/{$ARG_SOURCE}/{$ARG_ID}"
    const val CHAPTERS = "chapters?$ARG_URL={$ARG_URL}"
    const val BROWSER = "browser?$ARG_URL={$ARG_URL}"
    const val LIBRARY_DETAIL = "library/{$ARG_KEY}"
    const val READER = "reader?$ARG_DIR={$ARG_DIR}"

    val TABS = listOf(LIBRARY, BROWSE, DOWNLOADS, MORE)

    fun manga(
        source: String,
        id: String,
    ) = "manga/$source/${Uri.encode(id)}"

    fun chapters(url: String) = "chapters?$ARG_URL=${Uri.encode(url)}"

    fun browser(url: String = "") = "browser?$ARG_URL=${Uri.encode(url)}"

    fun libraryDetail(key: String) = "library/${Uri.encode(key)}"

    fun reader(directory: String) = "reader?$ARG_DIR=${Uri.encode(directory)}"
}
