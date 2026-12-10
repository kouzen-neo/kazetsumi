package com.kazetsumi.app.engine

import android.content.Context
import android.system.ErrnoException
import android.system.Os
import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Where an installed engine lives and what it contains. */
data class EngineHome(
    val dir: File,
    val launcher: File,
    val nativeLibDir: File,
    val version: String,
    val python: String,
    val galleryDl: String,
)

private data class EngineManifest(
    val engineVersion: String = "",
    val python: String = "",
    val galleryDl: String = "",
)

/**
 * Copies the engine from the APK into app storage the first time a version runs.
 *
 * Layout under files/engine/<version>/ (the PYTHONHOME):
 *   lib/python314.zip                 standard library (zipimport)
 *   lib/python3.14/lib-dynload/X.so   links to libpyext_X.so in the native library dir
 *   site.zip                          gallery-dl, its dependencies and kazetsumi_engine
 */
class EngineInstaller(
    private val context: Context,
) {
    private val mutex = Mutex()
    private var installed: EngineHome? = null

    suspend fun ensureInstalled(): EngineHome =
        mutex.withLock {
            installed ?: withContext(Dispatchers.IO) { install() }.also { installed = it }
        }

    private fun install(): EngineHome {
        val manifest = readManifest()
        val root = File(context.filesDir, ENGINE_DIR)
        val home = File(root, manifest.engineVersion)
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
        if (!File(home, READY_MARKER).exists()) {
            root.listFiles()?.forEach { it.deleteRecursively() }
            val staging = File(root, STAGING_DIR)
            populate(staging, nativeLibDir)
            if (!staging.renameTo(home)) throw IOException("Could not move the engine into $home")
            File(home, READY_MARKER).writeText(manifest.engineVersion)
            Log.i(TAG, "Installed engine ${manifest.engineVersion}")
        } else {
            relink(home, nativeLibDir)
        }
        val launcher = File(nativeLibDir, LAUNCHER_LIB)
        if (!launcher.exists()) throw IOException("Engine launcher missing for this device (${launcher.path})")
        return EngineHome(home, launcher, nativeLibDir, manifest.engineVersion, manifest.python, manifest.galleryDl)
    }

    private fun populate(
        target: File,
        nativeLibDir: File,
    ) {
        val lib = File(target, "lib")
        val dynload = File(lib, DYNLOAD_PATH)
        if (!dynload.mkdirs()) throw IOException("Could not create $dynload")
        copyAsset(STDLIB_ASSET, File(lib, STDLIB_FILE))
        copyAsset(SITE_ASSET, File(target, SITE_FILE))
        for (module in dynloadModules()) link(module, dynload, nativeLibDir)
    }

    /**
     * An app update moves the native library dir (/data/app/~~random/...), which leaves the
     * links of an already installed engine dangling. Point them at the current dir again.
     */
    private fun relink(
        home: File,
        nativeLibDir: File,
    ) {
        val dynload = File(home, "lib/$DYNLOAD_PATH")
        var fixed = 0
        for (module in dynloadModules()) {
            val link = File(dynload, "$module.so")
            val wanted = File(nativeLibDir, "$EXTENSION_PREFIX$module.so").path
            val current =
                try {
                    Os.readlink(link.path)
                } catch (_: ErrnoException) {
                    null
                }
            if (current == wanted) continue
            if (current != null && !link.delete()) throw IOException("Could not replace the link $link")
            link(module, dynload, nativeLibDir)
            fixed++
        }
        if (fixed > 0) Log.i(TAG, "Relinked $fixed extension modules to $nativeLibDir")
    }

    private fun link(
        module: String,
        dynload: File,
        nativeLibDir: File,
    ) {
        val source = File(nativeLibDir, "$EXTENSION_PREFIX$module.so")
        try {
            Os.symlink(source.path, File(dynload, "$module.so").path)
        } catch (e: ErrnoException) {
            throw IOException("Could not link extension module $module", e)
        }
    }

    private fun dynloadModules(): List<String> =
        context.assets
            .open(DYNLOAD_ASSET)
            .bufferedReader()
            .use { reader -> reader.readLines().filter { it.isNotBlank() } }

    private fun copyAsset(
        name: String,
        target: File,
    ) {
        context.assets.open(name).use { input -> target.outputStream().use { input.copyTo(it) } }
    }

    private fun readManifest(): EngineManifest =
        context.assets.open(MANIFEST_ASSET).bufferedReader().use { reader ->
            Gson()
                .fromJson(reader, EngineManifest::class.java)
                ?.takeIf { it.engineVersion.isNotBlank() }
                ?: throw IOException("Engine manifest is empty")
        }

    private companion object {
        const val TAG = "EngineInstaller"
        const val ENGINE_DIR = "engine"
        const val STAGING_DIR = ".staging"
        const val READY_MARKER = ".ready"
        const val MANIFEST_ASSET = "engine/manifest.json"
        const val STDLIB_ASSET = "engine/python314.zip"
        const val SITE_ASSET = "engine/site.zip"
        const val DYNLOAD_ASSET = "engine/dynload.txt"
        const val STDLIB_FILE = "python314.zip"
        const val SITE_FILE = "site.zip"
        const val DYNLOAD_PATH = "python3.14/lib-dynload"
        const val EXTENSION_PREFIX = "libpyext_"
        const val LAUNCHER_LIB = "libkzpy.so"
    }
}
