package com.kazetsumi.app.engine

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Outcome of an engine update check or install. */
sealed interface EngineUpdateResult {
    data class UpToDate(
        val version: String,
    ) : EngineUpdateResult

    data class Updated(
        val version: String,
    ) : EngineUpdateResult

    data class Failed(
        val message: String,
    ) : EngineUpdateResult
}

/**
 * Installs a newer gallery-dl from PyPI without a new APK.
 *
 * The wheel is pure Python and importable as a zip, so it goes first on the engine's
 * PYTHONPATH and shadows the bundled copy. It is checked against PyPI's SHA-256, then the
 * engine must start and report the new version; otherwise it is removed again (rollback).
 */
class EngineUpdater(
    context: Context,
    private val http: () -> OkHttpClient,
) {
    private val overlayDir = File(context.filesDir, OVERLAY_DIR)
    lateinit var engine: EngineClient

    /** The installed update, if any; [EngineRunner] puts it before the bundled engine. */
    fun overlay(): File? = File(overlayDir, OVERLAY_FILE).takeIf { it.exists() }

    fun removeUpdate() {
        overlayDir.deleteRecursively()
    }

    suspend fun update(currentVersion: String): EngineUpdateResult =
        withContext(Dispatchers.IO) {
            try {
                val release = latestRelease()
                if (!isNewer(release.version, currentVersion)) return@withContext EngineUpdateResult.UpToDate(currentVersion)
                install(release)
            } catch (e: IOException) {
                Log.w(TAG, "Engine update failed", e)
                EngineUpdateResult.Failed(e.message.orEmpty())
            } catch (e: JsonParseException) {
                Log.w(TAG, "Unexpected PyPI response", e)
                EngineUpdateResult.Failed(e.message.orEmpty())
            }
        }

    private suspend fun install(release: Release): EngineUpdateResult {
        overlayDir.mkdirs()
        val staging = File(overlayDir, "$OVERLAY_FILE.part")
        download(release.url, staging)
        val digest = sha256(staging)
        if (!digest.equals(release.sha256, ignoreCase = true)) {
            staging.delete()
            return EngineUpdateResult.Failed("Checksum mismatch for gallery-dl ${release.version}")
        }
        val target = File(overlayDir, OVERLAY_FILE)
        val previous = File(overlayDir, "$OVERLAY_FILE.previous")
        if (target.exists()) target.renameTo(previous)
        if (!staging.renameTo(target)) throw IOException("Could not install the engine update")

        val reported = engine.runningVersion()
        return if (reported == release.version) {
            previous.delete()
            Log.i(TAG, "Engine updated to gallery-dl ${release.version}")
            EngineUpdateResult.Updated(release.version)
        } else {
            target.delete()
            if (previous.exists()) previous.renameTo(target)
            EngineUpdateResult.Failed("gallery-dl ${release.version} did not start (reported $reported); kept the old engine")
        }
    }

    private fun latestRelease(): Release {
        val request =
            Request
                .Builder()
                .url(PYPI_URL)
                .header("User-Agent", USER_AGENT)
                .build()
        val body =
            http().newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("PyPI answered ${response.code}")
                response.body?.string() ?: throw IOException("Empty PyPI response")
            }
        val project = Gson().fromJson(body, PypiProject::class.java) ?: throw IOException("Empty PyPI response")
        val version = project.info?.version ?: throw IOException("PyPI response has no version")
        val wheel =
            project.urls.orEmpty().firstOrNull { it.packageType == "bdist_wheel" && it.filename.orEmpty().endsWith(PURE_WHEEL) }
                ?: throw IOException("No pure-Python wheel for gallery-dl $version")
        val sha = wheel.digests?.sha256 ?: throw IOException("PyPI gave no checksum")
        return Release(version, wheel.url ?: throw IOException("PyPI gave no wheel URL"), sha)
    }

    private fun download(
        url: String,
        target: File,
    ) {
        val request =
            Request
                .Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
        http().newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Download failed with ${response.code}")
            val body = response.body ?: throw IOException("Empty download")
            target.outputStream().use { body.byteStream().copyTo(it) }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private data class Release(
        val version: String,
        val url: String,
        val sha256: String,
    )

    private data class PypiProject(
        val info: PypiInfo? = null,
        val urls: List<PypiFile>? = null,
    )

    private data class PypiInfo(
        val version: String? = null,
    )

    private data class PypiFile(
        val filename: String? = null,
        val url: String? = null,
        @SerializedName("packagetype") val packageType: String? = null,
        val digests: PypiDigests? = null,
    )

    private data class PypiDigests(
        val sha256: String? = null,
    )

    companion object {
        private const val TAG = "EngineUpdater"
        private const val OVERLAY_DIR = "engine-update"
        private const val OVERLAY_FILE = "gallery_dl.whl"
        private const val PYPI_URL = "https://pypi.org/pypi/gallery-dl/json"
        private const val PURE_WHEEL = "py3-none-any.whl"
        private const val USER_AGENT = "Kazetsumi engine updater"
        private const val BUFFER_SIZE = 64 * 1024

        /** Numeric comparison of dotted versions such as 1.32.22 and 1.33.0. */
        fun isNewer(
            candidate: String,
            current: String,
        ): Boolean {
            val a = candidate.split('.').map { it.toIntOrNull() ?: 0 }
            val b = current.split('.').map { it.toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }
    }
}
