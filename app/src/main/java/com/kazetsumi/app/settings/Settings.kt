package com.kazetsumi.app.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** User settings, kept in SharedPreferences and exposed as flows. */
class Settings(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** On by default: several ISPs in Indonesia block manga sites through DNS. */
    val useDoh = BooleanSetting(prefs, "use_doh", default = true)

    /** Downloads wait for an unmetered network. */
    val wifiOnly = BooleanSetting(prefs, "wifi_only", default = false)

    /** Adult titles and sites are hidden unless this is on. */
    val showAdult = BooleanSetting(prefs, "show_adult", default = false)

    /** Save chapters to the shared Download/Kazetsumi folder instead of the app's own folder. */
    val saveToDownloads = BooleanSetting(prefs, "save_to_downloads", default = true)

    /** "IMAGES", "PDF", or "CBZ": PDF and CBZ pack each chapter into one file without gallery clutter. */
    val downloadFormat =
        StringSetting(
            prefs,
            "download_format",
            default = FORMAT_IMAGES,
            allowed = setOf(FORMAT_IMAGES, FORMAT_PDF, FORMAT_CBZ),
        )

    /** "ORIGINAL", "BALANCED", or "COMPACT" PDF image scaling. */
    val pdfQuality =
        StringSetting(
            prefs,
            "pdf_quality",
            default = PDF_BALANCED,
            allowed = setOf(PDF_ORIGINAL, PDF_BALANCED, PDF_COMPACT),
        )

    /** Number of concurrent download queues ("1", "2", or "3"). */
    val parallelDownloads = StringSetting(prefs, "parallel_downloads", default = "1", allowed = setOf("1", "2", "3"))

    /** Reader layout: "WEBTOON", "PAGED_RTL" (manga), or "PAGED_LTR". */
    val readerMode =
        StringSetting(
            prefs,
            "reader_mode",
            default = READER_WEBTOON,
            allowed = setOf(READER_WEBTOON, READER_PAGED_RTL, READER_PAGED_LTR),
        )

    /** Small page, clock, and battery line while the reader controls are hidden. */
    val readerInfo = BooleanSetting(prefs, "reader_info", default = false)

    /** Reader background: "BLACK", "GRAY", or "WHITE". */
    val readerBackground =
        StringSetting(
            prefs,
            "reader_background",
            default = BACKGROUND_BLACK,
            allowed = setOf(BACKGROUND_BLACK, BACKGROUND_GRAY, BACKGROUND_WHITE),
        )

    /** Trim plain white or black borders around pages. */
    val trimBorders = BooleanSetting(prefs, "trim_borders", default = false)

    /** Keep the screen awake while reading. */
    val keepScreenOn = BooleanSetting(prefs, "keep_screen_on", default = true)

    /** Library layout: "GRID" of covers or "LIST" rows. */
    val libraryLayout = StringSetting(prefs, "library_layout", default = LAYOUT_GRID, allowed = setOf(LAYOUT_GRID, LAYOUT_LIST))

    /** Recent Browse searches, newest first, one per line. */
    val searchHistory = StringSetting(prefs, "search_history", default = "")

    fun rememberSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val next = (listOf(clean) + splitLines(searchHistory.value).filterNot { it == clean }).take(SEARCH_HISTORY_LIMIT)
        searchHistory.set(next.joinToString("\n"))
    }

    /** User-made Library categories, one per line, in the order they were added. */
    val customCategories = StringSetting(prefs, "custom_categories", default = "")

    /** [customCategories] as a list. */
    val categoryList: List<String> get() = splitLines(customCategories.value)

    fun addCategory(name: String) {
        val clean = name.trim()
        if (clean.isEmpty() || clean in categoryList) return
        customCategories.set((categoryList + clean).joinToString("\n"))
    }

    fun removeCategory(name: String) = customCategories.set((categoryList - name).joinToString("\n"))

    /** Library sort order: "RECENT", "TITLE", or "UNREAD". */
    val librarySort =
        StringSetting(
            prefs,
            "library_sort",
            default = SORT_RECENT,
            allowed = setOf(SORT_RECENT, SORT_TITLE, SORT_UNREAD),
        )

    /** Periodically check bookmarked manga for new chapters in the background. */
    val checkUpdates = BooleanSetting(prefs, "check_updates", default = false)

    /** Newest entry of the Updates page the user has seen, epoch milliseconds as text. */
    val updatesSeenAt = StringSetting(prefs, "updates_seen_at", default = "0")

    /**
     * The in-app browser retries sites that fail to load through DNS-over-HTTPS. Sites that
     * load normally (or through a VPN) are never rerouted.
     */
    val browserDoh = BooleanSetting(prefs, "browser_doh", default = true)

    /** Ad blocking in the in-app browser (AdGuard filter lists). */
    val blockAds = BooleanSetting(prefs, "block_ads", default = true)

    /** "SYSTEM", "LIGHT" or "DARK" (ThemeMode names). */
    val themeMode = StringSetting(prefs, "theme_mode", default = "SYSTEM")

    /** "MONOCHROME" or "WALLPAPER" (Palette names). An old "TEAL" reads as monochrome. */
    val palette = StringSetting(prefs, "palette", default = "MONOCHROME", allowed = setOf("MONOCHROME", "WALLPAPER"))

    /** Black background in dark mode. */
    val pureBlack = BooleanSetting(prefs, "pure_black", default = false)

    /** Source the Browse tab shows (a MangaSource key). */
    val browseSource = StringSetting(prefs, "browse_source", default = "mangadex")

    /** Chapter language for MangaDex; empty means every language. Other stored codes read as every language. */
    val language = StringSetting(prefs, "chapter_language", default = "", allowed = CHAPTER_LANGUAGES.toSet())

    /** Turn reader pages with the volume keys. */
    val volumeKeys = BooleanSetting(prefs, "volume_keys", default = false)

    /** Queue chapters found by the new-chapter check for download right away. */
    val autoDownload = BooleanSetting(prefs, "auto_download", default = false)

    /** Delete a downloaded chapter once it has been read to the end and the reader closes. */
    val deleteAfterReading = BooleanSetting(prefs, "delete_after_reading", default = false)

    /** Manga pages list chapters oldest first instead of newest first. */
    val oldestFirst = BooleanSetting(prefs, "chapters_oldest_first", default = false)

    /** Manga pages hide chapters already read. */
    val hideRead = BooleanSetting(prefs, "chapters_hide_read", default = false)

    private val booleans =
        listOf(
            useDoh,
            wifiOnly,
            showAdult,
            saveToDownloads,
            keepScreenOn,
            checkUpdates,
            browserDoh,
            blockAds,
            pureBlack,
            volumeKeys,
            autoDownload,
            oldestFirst,
            hideRead,
            readerInfo,
            deleteAfterReading,
            trimBorders,
        )
    private val strings =
        listOf(
            downloadFormat,
            pdfQuality,
            parallelDownloads,
            readerMode,
            librarySort,
            libraryLayout,
            readerBackground,
            customCategories,
            searchHistory,
            themeMode,
            palette,
            browseSource,
            language,
        )

    /** Every user setting by key, for backups. Values are Boolean or String. */
    fun exportValues(): Map<String, Any> = booleans.associate { it.key to it.value } + strings.associate { it.key to it.value }

    /** Applies values from [exportValues]; unknown keys and values of the wrong type are skipped. */
    fun importValues(values: Map<String, Any?>) {
        booleans.forEach { setting -> (values[setting.key] as? Boolean)?.let(setting::set) }
        strings.forEach { setting -> (values[setting.key] as? String)?.let(setting::set) }
    }

    companion object {
        private const val FILE = "settings"

        /** Non-blank lines of [text]. */
        fun splitLines(text: String): List<String> = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

        /** MangaDex codes offered for chapters: every language, English, Japanese, Korean, Chinese. */
        val CHAPTER_LANGUAGES = listOf("", "en", "ja", "ko", "zh")
        const val FORMAT_IMAGES = "IMAGES"
        const val FORMAT_PDF = "PDF"
        const val FORMAT_CBZ = "CBZ"
        const val PDF_ORIGINAL = "ORIGINAL"
        const val PDF_BALANCED = "BALANCED"
        const val PDF_COMPACT = "COMPACT"
        const val READER_WEBTOON = "WEBTOON"
        const val READER_PAGED_RTL = "PAGED_RTL"
        const val READER_PAGED_LTR = "PAGED_LTR"
        const val BACKGROUND_BLACK = "BLACK"
        const val BACKGROUND_GRAY = "GRAY"
        const val BACKGROUND_WHITE = "WHITE"
        const val SEARCH_HISTORY_LIMIT = 8
        const val LAYOUT_GRID = "GRID"
        const val LAYOUT_LIST = "LIST"
        const val SORT_RECENT = "RECENT"
        const val SORT_TITLE = "TITLE"
        const val SORT_UNREAD = "UNREAD"
    }
}

class BooleanSetting(
    private val prefs: SharedPreferences,
    val key: String,
    default: Boolean,
) {
    private val state = MutableStateFlow(prefs.getBoolean(key, default))
    val flow: StateFlow<Boolean> = state.asStateFlow()
    val value get() = state.value

    fun set(value: Boolean) {
        prefs.edit { putBoolean(key, value) }
        state.value = value
    }
}

class StringSetting(
    private val prefs: SharedPreferences,
    val key: String,
    default: String,
    /** Values still offered; anything else stored (from an older version) reads as [default]. */
    private val allowed: Set<String>? = null,
) {
    private val state =
        MutableStateFlow(
            (prefs.getString(key, default) ?: default).let { if (allowed == null || it in allowed) it else default },
        )
    val flow: StateFlow<String> = state.asStateFlow()
    val value get() = state.value

    fun set(value: String) {
        if (allowed != null && value !in allowed) return
        prefs.edit { putString(key, value) }
        state.value = value
    }
}
