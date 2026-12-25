package com.kazetsumi.app.ui

import android.net.Uri

/** Navigation routes. Arguments that may contain slashes are URL-encoded. */
object Routes {
    const val LIBRARY = "library"
    const val BROWSE = "browse"
    const val DOWNLOADS = "downloads"
    const val MORE = "more"
    const val SITES = "sites"
    const val UPDATES = "updates"

    /** Supported sites opened from the browser: picking one returns it in [PICKED_URL]. */
    const val SITES_PICK = "sites/pick"
    const val PICKED_URL = "picked_url"

    const val ARG_ID = "id"
    const val ARG_URL = "url"
    const val ARG_KEY = "key"
    const val ARG_DIR = "dir"
    const val ARG_PDF = "pdf"
    const val ARG_CBZ = "cbz"
    const val ARG_TITLE = "title"
    const val ARG_CHAPTER_URL = "chapter_url"
    const val ARG_MANGA_KEY = "manga_key"

    const val ARG_SOURCE = "source"
    const val MANGA = "manga/{$ARG_SOURCE}/{$ARG_ID}"
    const val CHAPTERS = "chapters?$ARG_URL={$ARG_URL}"
    const val BROWSER = "browser?$ARG_URL={$ARG_URL}"
    const val ARG_QUERY = "query"
    const val SEARCH_ALL = "search_all?$ARG_QUERY={$ARG_QUERY}"
    const val ARG_SECTION = "section"
    const val MORE_SECTION = "more/{$ARG_SECTION}"
    const val LIBRARY_DETAIL = "library/{$ARG_KEY}"
    const val READER =
        "reader?$ARG_DIR={$ARG_DIR}&$ARG_PDF={$ARG_PDF}&$ARG_CBZ={$ARG_CBZ}&$ARG_URL={$ARG_URL}" +
            "&$ARG_TITLE={$ARG_TITLE}&$ARG_CHAPTER_URL={$ARG_CHAPTER_URL}&$ARG_MANGA_KEY={$ARG_MANGA_KEY}"

    val TABS = listOf(LIBRARY, BROWSE, DOWNLOADS, MORE)

    fun manga(
        source: String,
        id: String,
    ) = "manga/$source/${Uri.encode(id)}"

    fun chapters(url: String) = "chapters?$ARG_URL=${Uri.encode(url)}"

    fun browser(url: String = "") = "browser?$ARG_URL=${Uri.encode(url)}"

    fun searchAll(query: String) = "search_all?$ARG_QUERY=${Uri.encode(query)}"

    fun moreSection(section: String) = "more/$section"

    fun libraryDetail(key: String) = "library/${Uri.encode(key)}"

    fun reader(
        directory: String = "",
        pdfPath: String = "",
        cbzPath: String = "",
        onlineUrl: String = "",
        title: String = "",
        chapterUrl: String = "",
        mangaKey: String = "",
    ) = "reader?$ARG_DIR=${Uri.encode(directory)}" +
        "&$ARG_PDF=${Uri.encode(pdfPath)}" +
        "&$ARG_CBZ=${Uri.encode(cbzPath)}" +
        "&$ARG_URL=${Uri.encode(onlineUrl)}" +
        "&$ARG_TITLE=${Uri.encode(title)}" +
        "&$ARG_CHAPTER_URL=${Uri.encode(chapterUrl)}" +
        "&$ARG_MANGA_KEY=${Uri.encode(mangaKey)}"
}
