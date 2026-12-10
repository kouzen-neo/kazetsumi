package com.kazetsumi.app.browser

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * AdGuard's own filter lists (Base and Mobile Ads, the "optimized" builds AdGuard ships for
 * Android), downloaded at runtime, cached in app storage and refreshed every few days. The
 * lists are not bundled with the app; they are fetched from AdGuard like any ad blocker does.
 */
class AdFilters(
    context: Context,
    private val http: () -> OkHttpClient,
) {
    private val dir = File(context.filesDir, DIR)
    private val mutex = Mutex()

    @Volatile
    var rules: FilterRules = builtIn()
        private set

    private var loaded = false

    /** Loads cached lists, downloading or refreshing them when missing or stale. */
    suspend fun ensureLoaded() =
        mutex.withLock {
            if (loaded && LISTS.none { stale(file(it)) }) return@withLock
            withContext(Dispatchers.IO) {
                for (list in LISTS) {
                    val file = file(list)
                    if (stale(file)) download(list, file)
                }
                rules = parse()
                loaded = true
                Log.i(TAG, "Ad filters: ${rules.hostRuleCount} hosts, ${rules.hidingRuleCount} hiding rules")
            }
        }

    /** Never blocks the page's own site, even if a list names it. */
    fun isBlocked(
        url: Uri,
        pageHost: String?,
    ): Boolean {
        val host = url.host ?: return false
        if (pageHost != null && RedirectGuard.sameSite(host, pageHost)) return false
        return rules.isBlockedHost(host)
    }

    fun hidingCss(host: String): String = rules.hidingCss(host)

    private fun download(
        list: FilterList,
        target: File,
    ) {
        try {
            if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create $dir")
            val request = Request.Builder().url(list.url).build()
            http().newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("${list.name} answered ${response.code}")
                val body = response.body ?: throw IOException("${list.name} sent no data")
                val partial = File(dir, "${target.name}.part")
                partial.outputStream().use { body.byteStream().copyTo(it) }
                if (!partial.renameTo(target)) throw IOException("Could not save ${target.name}")
            }
            Log.i(TAG, "Downloaded ${list.name}")
        } catch (e: IOException) {
            // A stale or missing list only means weaker blocking; the built-in hosts still apply.
            Log.w(TAG, "Could not download ${list.name}", e)
        }
    }

    private fun parse(): FilterRules {
        val builder = FilterRules.Builder().addHosts(AdBlocker.BUILT_IN_HOSTS)
        for (list in LISTS) {
            val file = file(list)
            if (!file.isFile) continue
            try {
                file.bufferedReader().useLines { builder.addLines(it) }
            } catch (e: IOException) {
                Log.w(TAG, "Could not read ${list.name}", e)
            }
        }
        return builder.build()
    }

    private fun builtIn() = FilterRules.Builder().addHosts(AdBlocker.BUILT_IN_HOSTS).build()

    private fun file(list: FilterList) = File(dir, list.fileName)

    private fun stale(file: File) = !file.isFile || System.currentTimeMillis() - file.lastModified() > MAX_AGE_MS

    private data class FilterList(
        val name: String,
        val url: String,
        val fileName: String,
    )

    private companion object {
        const val TAG = "AdFilters"
        const val DIR = "filters"
        val MAX_AGE_MS = TimeUnit.DAYS.toMillis(4)
        val LISTS =
            listOf(
                FilterList("AdGuard Base", "https://filters.adtidy.org/android/filters/2_optimized.txt", "adguard-base.txt"),
                FilterList("AdGuard Mobile Ads", "https://filters.adtidy.org/android/filters/11_optimized.txt", "adguard-mobile.txt"),
            )
    }
}
