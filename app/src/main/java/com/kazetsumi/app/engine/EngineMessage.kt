package com.kazetsumi.app.engine

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import com.kazetsumi.source.api.IsoDates

/** Raw protocol line as Gson reads it; every field is optional. */
internal data class EngineMessage(
    val event: String? = null,
    @SerializedName("gallery_dl") val galleryDl: String? = null,
    val python: String? = null,
    val site: String? = null,
    val kind: String? = null,
    val title: String? = null,
    val url: String? = null,
    val chapter: Double? = null,
    @SerializedName("chapter_minor") val chapterMinor: String? = null,
    val lang: String? = null,
    val count: Int? = null,
    val page: Int? = null,
    val path: String? = null,
    val skipped: Boolean? = null,
    val ok: Boolean? = null,
    val message: String? = null,
    val kinds: List<String>? = null,
    val date: String? = null,
    val headers: Map<String, String>? = null,
)

object EngineProtocol {
    private val gson = Gson()

    /** Parses one stdout line; null for lines that are not protocol events. */
    fun parse(line: String): EngineEvent? {
        val message =
            try {
                gson.fromJson(line, EngineMessage::class.java)
            } catch (e: JsonParseException) {
                return null
            } ?: return null
        return when (message.event) {
            "hello" -> EngineEvent.Hello(message.galleryDl.orEmpty(), message.python.orEmpty())
            "extractor" -> EngineEvent.Extractor(message.site.orEmpty(), message.kind.orEmpty())
            "manga" -> EngineEvent.Manga(message.title.orEmpty(), message.site.orEmpty())
            "chapter" -> message.url?.let { EngineEvent.Chapter(message.toChapter(it)) }
            "page" ->
                EngineEvent.Page(
                    page = message.page ?: 0,
                    count = message.count ?: 0,
                    path = message.path.orEmpty(),
                    skipped = message.skipped == true,
                    ok = message.ok == true,
                )
            "page_url" ->
                message.url?.let {
                    EngineEvent.PageUrl(
                        RemotePage(
                            page = message.page ?: 0,
                            count = message.count ?: 0,
                            url = it,
                            headers = message.headers.orEmpty(),
                        ),
                    )
                }
            "directory" -> message.path?.let { EngineEvent.Directory(it) }
            "site" -> message.site?.let { EngineEvent.Site(SiteInfo(it, message.url.orEmpty(), message.kinds.orEmpty())) }
            "result" ->
                EngineEvent.Result(
                    if (message.ok == true) {
                        null
                    } else {
                        EngineFailure(ErrorKind.fromWire(message.kind), message.message.orEmpty())
                    },
                )
            else -> null
        }
    }

    private fun EngineMessage.toChapter(url: String) =
        ChapterInfo(
            url = url,
            number = chapterNumber(chapter, chapterMinor),
            title = title.orEmpty(),
            language = lang.orEmpty(),
            pageCount = count ?: 0,
            publishedAt = IsoDates.parseEpochMillis(date),
        )

    /** 67.0 with minor ".5" becomes "67.5"; 12.0 becomes "12". */
    internal fun chapterNumber(
        chapter: Double?,
        minor: String?,
    ): String {
        if (chapter == null) return ""
        val whole = if (chapter % 1.0 == 0.0) chapter.toLong().toString() else chapter.toString()
        return whole + minor.orEmpty()
    }
}
