package com.kazetsumi.app.engine

import kotlinx.coroutines.flow.Flow
import java.io.File

/** Result of listing the chapters behind a URL. */
data class ChapterList(
    val mangaTitle: String,
    val site: String,
    val chapters: List<ChapterInfo>,
    val failure: EngineFailure?,
    /** gallery-dl's extractor kind for the URL, such as "manga" or "chapter". */
    val kind: String = "",
) {
    /** The URL points at one chapter rather than a whole title. */
    val isSingleChapter get() = kind == "chapter" && chapters.size == 1
}

/** Result of listing the page URLs behind one chapter URL. */
data class PageList(
    val pages: List<RemotePage>,
    val failure: EngineFailure?,
)

/** Whether gallery-dl supports a URL, and with which site. */
data class ProbeResult(
    val site: String,
    val kind: String,
    val failure: EngineFailure?,
) {
    val supported get() = failure == null && site.isNotEmpty()
}

/** Network options for one engine run. */
data class EngineOptions(
    val useDoh: Boolean,
    /** Netscape cookies file exported from the in-app browser, if any. */
    val cookies: File? = null,
)

/** The app's view of the engine commands (see kazetsumi_engine/__main__.py). */
class EngineClient(
    private val runner: EngineRunner,
    private val installer: EngineInstaller,
) {
    suspend fun engineHome(): EngineHome = installer.ensureInstalled()

    suspend fun probe(
        url: String,
        options: EngineOptions,
    ): ProbeResult {
        var site = ""
        var kind = ""
        var failure: EngineFailure? = null
        runner.run(args("probe", url, options)).collect { event ->
            when (event) {
                is EngineEvent.Extractor -> {
                    site = event.site
                    kind = event.kind
                }
                is EngineEvent.Result -> failure = event.failure
                else -> Unit
            }
        }
        return ProbeResult(site, kind, failure)
    }

    suspend fun listChapters(
        url: String,
        options: EngineOptions,
    ): ChapterList {
        var title = ""
        var site = ""
        val chapters = mutableListOf<ChapterInfo>()
        var failure: EngineFailure? = null
        var kind = ""
        runner.run(args("list", url, options)).collect { event ->
            when (event) {
                is EngineEvent.Extractor -> kind = event.kind
                is EngineEvent.Manga -> {
                    title = event.title
                    site = event.site
                }
                is EngineEvent.Chapter -> chapters += event.info
                is EngineEvent.Result -> failure = event.failure
                else -> Unit
            }
        }
        return ChapterList(title, site, chapters, failure, kind)
    }

    suspend fun listPages(
        url: String,
        options: EngineOptions,
    ): PageList {
        val pages = mutableListOf<RemotePage>()
        var failure: EngineFailure? = null
        runner.run(args("pages", url, options)).collect { event ->
            when (event) {
                is EngineEvent.PageUrl -> pages += event.info
                is EngineEvent.Result -> failure = event.failure
                else -> Unit
            }
        }
        return PageList(pages, failure)
    }

    fun download(
        url: String,
        destination: File,
        archive: File?,
        options: EngineOptions,
        /** The destination is shared storage (Download/...), which refuses gallery-dl's .part files. */
        sharedStorage: Boolean = false,
    ): Flow<EngineEvent> {
        val extra =
            buildList {
                add("--dest")
                add(destination.path)
                if (archive != null) {
                    add("--archive")
                    add(archive.path)
                }
                if (sharedStorage) add("--shared-storage")
            }
        return runner.run(args("download", url, options) + extra)
    }

    suspend fun sites(): Pair<List<SiteInfo>, EngineFailure?> {
        val sites = mutableListOf<SiteInfo>()
        var failure: EngineFailure? = null
        runner.run(listOf("sites")).collect { event ->
            when (event) {
                is EngineEvent.Site -> sites += event.info
                is EngineEvent.Result -> failure = event.failure
                else -> Unit
            }
        }
        return sites to failure
    }

    /** Version reported by the engine as it starts, including an installed update. */
    suspend fun runningVersion(): String? {
        var version: String? = null
        runner.run(listOf("sites")).collect { event -> if (event is EngineEvent.Hello) version = event.galleryDl }
        return version
    }

    private fun args(
        command: String,
        url: String,
        options: EngineOptions,
    ): List<String> =
        buildList {
            add(command)
            if (options.useDoh) add("--doh")
            options.cookies?.takeIf { it.exists() }?.let {
                add("--cookies")
                add(it.path)
            }
            add(url)
        }
}
