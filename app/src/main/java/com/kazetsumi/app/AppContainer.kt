package com.kazetsumi.app

import android.content.Context
import com.kazetsumi.app.BuildConfig
import com.kazetsumi.app.browser.AdFilters
import com.kazetsumi.app.browser.CookieExport
import com.kazetsumi.app.browser.DohWebFetcher
import com.kazetsumi.app.download.DownloadItem
import com.kazetsumi.app.download.DownloadNotifier
import com.kazetsumi.app.download.DownloadRequest
import com.kazetsumi.app.download.DownloadScheduler
import com.kazetsumi.app.engine.AppUpdater
import com.kazetsumi.app.engine.EngineClient
import com.kazetsumi.app.engine.EngineInstaller
import com.kazetsumi.app.engine.EngineOptions
import com.kazetsumi.app.engine.EngineRunner
import com.kazetsumi.app.engine.EngineUpdater
import com.kazetsumi.app.library.LibraryStore
import com.kazetsumi.app.library.LibraryUpdates
import com.kazetsumi.app.library.RecentStore
import com.kazetsumi.app.net.Http
import com.kazetsumi.app.settings.Settings
import com.kazetsumi.app.sites.SiteCatalog
import com.kazetsumi.app.sites.SourcePacks
import com.kazetsumi.source.api.MangaSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** App-wide singletons, created once in [KazetsumiApplication]. */
class AppContainer(
    /** The application context. */
    val context: Context,
) {
    val settings = Settings(context)
    private val http = Http()
    val httpClient get() = http.client(settings.useDoh.value)

    private val installer = EngineInstaller(context)
    val updater = EngineUpdater(context) { httpClient }
    val appUpdater = AppUpdater(BuildConfig.VERSION_NAME) { httpClient }
    val engine = EngineClient(EngineRunner(context, installer, updater::overlay), installer)
    val cookies = CookieExport(context)
    val adFilters = AdFilters(context) { httpClient }
    val dohWeb = DohWebFetcher { http.browser }
    val notifier = DownloadNotifier(context)
    val scheduler = DownloadScheduler(context)
    val library = LibraryStore(context)
    val recent = RecentStore(context)

    /** Native Browse sources come from the downloaded source pack (built in for debug builds). */
    val packs = SourcePacks(context) { httpClient }.apply { loadAtStart() }

    /** Sources of the pack in use, in picker order; empty until a pack is installed. */
    val sources: List<MangaSource> get() = packs.sources

    val sites = SiteCatalog(engine)

    fun source(key: String): MangaSource? = sources.firstOrNull { it.key == key }

    /** Work that must finish even when the screen that started it is gone. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        updater.engine = engine
        LibraryUpdates.syncSchedule(context, settings.checkUpdates.value, settings.wifiOnly.value)
    }

    fun engineOptions() = EngineOptions(useDoh = settings.useDoh.value, cookies = cookies.file())

    private val parallelism get() = settings.parallelDownloads.value.toIntOrNull() ?: 1

    fun enqueue(requests: List<DownloadRequest>) = scheduler.enqueue(requests, settings.wifiOnly.value, parallelism)

    fun retryDownload(item: DownloadItem) = scheduler.retry(item, settings.wifiOnly.value, parallelism)

    fun resumeDownloads(items: List<DownloadItem>) = scheduler.resumeAll(items, settings.wifiOnly.value, parallelism)

    fun startDownloadNow(item: DownloadItem) = scheduler.startNow(item, settings.wifiOnly.value)
}
