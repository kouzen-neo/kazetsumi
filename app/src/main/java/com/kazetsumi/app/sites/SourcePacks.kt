package com.kazetsumi.app.sites

import android.content.Context
import android.util.Log
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.kazetsumi.source.api.MangaSource
import com.kazetsumi.source.api.OtherSite
import com.kazetsumi.source.api.SiteLink
import com.kazetsumi.source.api.SourcePack
import dalvik.system.DexClassLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/** The source pack in use, if any. */
data class LoadedPack(
    val version: String,
    /** True in debug builds, where the sources are compiled in instead of downloaded. */
    val builtIn: Boolean,
    val sources: List<MangaSource>,
    val startSites: List<SiteLink>,
    val searchSites: List<OtherSite>,
)

/** A pack offered by the release page. */
data class PackRelease(
    val version: String,
    val url: String,
)

/**
 * Downloads, checks and loads the source pack. Release builds ship no sources: the pack comes
 * from the GitHub release of [RELEASES], is checked by [PackFile], stored read-only in the app's
 * own files and loaded with a DexClassLoader. Debug builds use the `:sources` module directly.
 */
class SourcePacks(
    private val context: Context,
    private val http: () -> OkHttpClient,
) {
    private val dir = File(context.filesDir, "sources")
    private val _pack = MutableStateFlow<LoadedPack?>(null)
    val pack: StateFlow<LoadedPack?> = _pack.asStateFlow()

    /** Why the installed pack could not be loaded at start, if it could not. */
    var loadError: String? = null
        private set

    val sources: List<MangaSource> get() = _pack.value?.sources.orEmpty()

    /** Loads the built-in or installed pack; quick, so it runs while the app starts. */
    fun loadAtStart() {
        val builtIn = builtInPack()
        if (builtIn != null) {
            _pack.value = describe(builtIn, BUILT_IN_VERSION, builtIn = true)
            return
        }
        val file = installedFile() ?: return
        try {
            val manifest = PackFile.verify(file.readBytes())
            _pack.value = describe(load(file, manifest), manifest.version, builtIn = false)
        } catch (e: IOException) {
            Log.w(TAG, "Installed source pack not loaded", e)
            loadError = e.message
        }
    }

    /** The newest pack on the release page. */
    suspend fun latest(): PackRelease =
        withContext(Dispatchers.IO) {
            val request =
                Request
                    .Builder()
                    .url(LATEST_API)
                    .header("Accept", "application/vnd.github+json")
                    .build()
            val body =
                http().newCall(request).execute().use { response ->
                    if (response.code == HTTP_NOT_FOUND) throw IOException("No source pack has been released yet")
                    if (!response.isSuccessful) throw IOException("GitHub answered ${response.code}")
                    response.body?.string() ?: throw IOException("Empty answer from GitHub")
                }
            try {
                val root = JsonParser.parseString(body).asJsonObject
                val asset =
                    root.getAsJsonArray("assets").map { it.asJsonObject }.firstOrNull { it.get("name").asString.endsWith(PACK_EXTENSION) }
                        ?: throw IOException("The latest release has no $PACK_EXTENSION file")
                PackRelease(root.get("tag_name").asString.removePrefix("v"), asset.get("browser_download_url").asString)
            } catch (e: JsonParseException) {
                throw IOException("Unexpected answer from GitHub", e)
            } catch (e: IllegalStateException) {
                throw IOException("Unexpected answer from GitHub", e)
            }
        }

    /** Downloads [release], checks it and switches to it; the old pack stays if anything fails. */
    suspend fun install(release: PackRelease): LoadedPack =
        withContext(Dispatchers.IO) {
            val bytes =
                http().newCall(Request.Builder().url(release.url).build()).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("Download failed: ${response.code}")
                    response.body?.bytes() ?: throw IOException("Empty download")
                }
            installBytes(bytes)
        }

    /**
     * Checks a pack's bytes (downloaded, or a .kzs file the user picked, as contributors do to try
     * a pack) and switches to it; the old pack stays if anything fails.
     */
    suspend fun installBytes(bytes: ByteArray): LoadedPack =
        withContext(Dispatchers.IO) {
            val manifest = PackFile.verify(bytes)
            dir.mkdirs()
            val target = File(dir, "pack-${manifest.version.replace(Regex("[^0-9A-Za-z.]"), "_")}$PACK_EXTENSION")
            if (target.exists()) {
                target.setWritable(true)
                target.delete()
            }
            target.writeBytes(bytes)
            // Android 14 refuses to load code from a file the app can still write.
            target.setReadOnly()
            val loaded = describe(load(target, manifest), manifest.version, builtIn = false)
            dir.listFiles()?.filter { it != target }?.forEach { old ->
                old.setWritable(true)
                if (!old.delete()) Log.w(TAG, "Could not delete old pack ${old.name}")
            }
            loadError = null
            _pack.value = loaded
            Log.i(TAG, "Source pack ${manifest.version} installed: ${loaded.sources.map { it.key }}")
            loaded
        }

    /** Removes the downloaded pack; Browse is empty until one is installed again. */
    fun remove() {
        if (_pack.value?.builtIn == true) return
        dir.listFiles()?.forEach { file ->
            file.setWritable(true)
            if (!file.delete()) Log.w(TAG, "Could not delete ${file.name}")
        }
        _pack.value = null
    }

    private fun installedFile(): File? = dir.listFiles()?.filter { it.name.endsWith(PACK_EXTENSION) }?.maxByOrNull { it.lastModified() }

    private fun load(
        file: File,
        manifest: PackManifest,
    ): SourcePack {
        try {
            val loader = DexClassLoader(file.path, null, null, javaClass.classLoader)
            return loader.loadClass(manifest.entry).getDeclaredConstructor().newInstance() as SourcePack
        } catch (e: ReflectiveOperationException) {
            throw IOException("Source pack ${manifest.version} could not start: ${e.javaClass.simpleName}", e)
        } catch (e: ClassCastException) {
            throw IOException("Source pack ${manifest.version} is not a Kazetsumi pack", e)
        } catch (e: LinkageError) {
            // Built against types this app no longer has.
            throw IOException("Source pack ${manifest.version} does not fit this app version", e)
        }
    }

    private fun describe(
        pack: SourcePack,
        version: String,
        builtIn: Boolean,
    ) = LoadedPack(version, builtIn, pack.sources(http), pack.startSites, pack.searchSites)

    /** The `:sources` module, present only in debug builds. */
    private fun builtInPack(): SourcePack? =
        try {
            Class.forName(BUILT_IN_ENTRY).getDeclaredConstructor().newInstance() as SourcePack
        } catch (e: ClassNotFoundException) {
            null
        }

    private companion object {
        const val TAG = "SourcePacks"
        const val BUILT_IN_ENTRY = "com.kazetsumi.sources.Pack"
        const val BUILT_IN_VERSION = "built-in"
        const val PACK_EXTENSION = ".kzs"
        const val HTTP_NOT_FOUND = 404

        /** Public release-only repository; the pack's code lives in this app's repository. */
        const val RELEASES = "Notko-dump/kazetsumi-sources"
        const val LATEST_API = "https://api.github.com/repos/$RELEASES/releases/latest"
    }
}
