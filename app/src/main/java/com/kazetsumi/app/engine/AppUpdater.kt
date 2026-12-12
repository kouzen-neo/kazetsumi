package com.kazetsumi.app.engine

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

sealed interface AppUpdateResult {
    data class UpToDate(
        val version: String,
    ) : AppUpdateResult

    data class Available(
        val version: String,
        val url: String,
    ) : AppUpdateResult

    data class Failed(
        val message: String,
    ) : AppUpdateResult
}

/** Checks GitHub Releases for a newer Kazetsumi APK version. */
class AppUpdater(
    private val currentVersion: String,
    private val http: () -> OkHttpClient,
) {
    suspend fun check(): AppUpdateResult =
        withContext(Dispatchers.IO) {
            val request =
                Request
                    .Builder()
                    .url(LATEST_API)
                    .header("Accept", "application/vnd.github+json")
                    .build()
            try {
                val body =
                    http().newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@withContext AppUpdateResult.Failed("GitHub answered ${response.code}")
                        response.body?.string() ?: return@withContext AppUpdateResult.Failed("Empty answer from GitHub")
                    }
                val root = JsonParser.parseString(body).asJsonObject
                val latest = root.get("tag_name").asString.removePrefix("v")
                val url = root.get("html_url").asString
                if (isNewer(latest, currentVersion)) {
                    AppUpdateResult.Available(latest, url)
                } else {
                    AppUpdateResult.UpToDate(currentVersion)
                }
            } catch (e: IOException) {
                AppUpdateResult.Failed(e.message ?: "Network error")
            } catch (e: JsonParseException) {
                AppUpdateResult.Failed("Unexpected answer from GitHub")
            } catch (e: IllegalStateException) {
                AppUpdateResult.Failed("Unexpected answer from GitHub")
            } catch (e: NullPointerException) {
                AppUpdateResult.Failed("Unexpected answer from GitHub")
            }
        }

    companion object {
        private const val LATEST_API = "https://api.github.com/repos/kouzen-neo/kazetsumi/releases/latest"

        /** True when [latest] is a higher semantic version than [current] (ignoring suffixes like -dev/-debug). */
        fun isNewer(
            latest: String,
            current: String,
        ): Boolean {
            val l = parseSemver(latest)
            val c = parseSemver(current)
            val count = maxOf(l.size, c.size)
            for (i in 0 until count) {
                val lv = l.getOrElse(i) { 0 }
                val cv = c.getOrElse(i) { 0 }
                if (lv != cv) return lv > cv
            }
            return false
        }

        private fun parseSemver(version: String): List<Int> =
            version
                .removePrefix("v")
                .substringBefore('-')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }
    }
}
