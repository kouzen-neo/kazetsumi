package com.kazetsumi.app.sites

import com.kazetsumi.app.engine.EngineClient
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.engine.SiteInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The sites the installed gallery-dl supports, asked from the engine once per app run and shared
 * by the Supported sites screen and the browser (start page count, address bar suggestions).
 */
class SiteCatalog(
    private val engine: EngineClient,
) {
    private val mutex = Mutex()
    private val _sites = MutableStateFlow<List<SiteInfo>>(emptyList())
    val sites: StateFlow<List<SiteInfo>> = _sites.asStateFlow()

    /** Loads the list unless it is already here; [force] asks the engine again (after an engine update). */
    suspend fun load(force: Boolean = false): EngineFailure? =
        mutex.withLock {
            if (!force && _sites.value.isNotEmpty()) return null
            val (found, failure) = engine.sites()
            if (found.isNotEmpty()) _sites.value = found
            failure
        }

    /** Manga sites whose name or address contains [query], for address bar suggestions. */
    fun suggest(
        query: String,
        showAdult: Boolean,
        limit: Int = SUGGESTIONS,
    ): List<SiteInfo> {
        val text = query.trim()
        if (text.length < MIN_QUERY || text.contains("/") || text.contains(" ")) return emptyList()
        return _sites.value
            .filter { isManga(it) && (showAdult || !isAdult(it)) && (it.name.contains(text, true) || it.url.contains(text, true)) }
            .sortedBy { !it.name.startsWith(text, true) }
            .take(limit)
    }

    companion object {
        /** Extractor kinds that mean a site hosts manga, webtoons or comics. */
        private val MANGA_KINDS = setOf("manga", "chapter", "comic", "episode", "series", "issue")

        /** Site names that suggest adult content; hidden unless the setting allows it. */
        private val ADULT_PATTERN =
            Regex(
                "hentai|porn|xxx|nsfw|booru|rule34|e621|e-hentai|exhentai|nhentai|sex|nude|erotic|lewd|xvideo|fapello|coomer|kemono|imagefap|motherless",
            )
        private const val SUGGESTIONS = 5
        private const val MIN_QUERY = 2

        fun isManga(site: SiteInfo) = site.kinds.any { it in MANGA_KINDS }

        fun isAdult(site: SiteInfo) = ADULT_PATTERN.containsMatchIn(site.name + site.url)
    }
}
