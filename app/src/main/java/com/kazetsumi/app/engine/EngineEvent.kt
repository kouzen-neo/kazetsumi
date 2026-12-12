package com.kazetsumi.app.engine

/** Causes reported by the engine; wire names match engine/python/kazetsumi_engine/errors.py. */
enum class ErrorKind(
    val wireName: String,
) {
    UNSUPPORTED("unsupported"),
    DNS("dns"),
    BLOCKED_CONNECTION("blocked_connection"),
    BLOCKED_TLS("blocked_tls"),
    CLOUDFLARE("cloudflare"),
    LOGIN_REQUIRED("login_required"),
    NOT_FOUND("not_found"),
    SITE_CHANGED("site_changed"),
    NETWORK("network"),
    UNKNOWN("unknown"),

    /** The engine process itself failed (not an error reported by gallery-dl). */
    ENGINE("engine"),
    ;

    companion object {
        fun fromWire(name: String?): ErrorKind = entries.firstOrNull { it.wireName == name } ?: UNKNOWN
    }
}

data class EngineFailure(
    val kind: ErrorKind,
    val message: String,
)

data class ChapterInfo(
    val url: String,
    /** Chapter number as the site writes it, for example "67.5"; empty when unknown. */
    val number: String,
    val title: String,
    val language: String,
    val pageCount: Int,
    /** UTC epoch milliseconds when the chapter was published, or 0 when unknown. */
    val publishedAt: Long = 0L,
)

/** One remote image URL of a chapter, used by the online reader. */
data class RemotePage(
    val page: Int,
    val count: Int,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

/** A site gallery-dl supports; [kinds] are its extractor types such as "manga" or "chapter". */
data class SiteInfo(
    val name: String,
    val url: String,
    val kinds: List<String>,
)

/** One line of the engine's JSON protocol, see kazetsumi_engine/__main__.py. */
sealed interface EngineEvent {
    data class Hello(
        val galleryDl: String,
        val python: String,
    ) : EngineEvent

    data class Extractor(
        val site: String,
        val kind: String,
    ) : EngineEvent

    data class Manga(
        val title: String,
        val site: String,
    ) : EngineEvent

    data class Chapter(
        val info: ChapterInfo,
    ) : EngineEvent

    data class Page(
        val page: Int,
        val count: Int,
        val path: String,
        val skipped: Boolean,
        val ok: Boolean,
    ) : EngineEvent

    data class PageUrl(
        val info: RemotePage,
    ) : EngineEvent

    data class Site(
        val info: SiteInfo,
    ) : EngineEvent

    /** Folder the following pages are saved in. */
    data class Directory(
        val path: String,
    ) : EngineEvent

    /** Always the last event of a run; [failure] is null on success. */
    data class Result(
        val failure: EngineFailure?,
    ) : EngineEvent
}
