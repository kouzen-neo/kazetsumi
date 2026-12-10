package com.kazetsumi.app.download

import android.content.Context
import android.media.MediaScannerConnection
import android.util.Log
import androidx.core.content.edit
import java.io.File

/**
 * Tells Android's media index (MediaStore) about files in the shared Download folder.
 *
 * The engine writes pages with plain file paths from its own process, and those files do not
 * reach MediaStore by themselves. File pickers, galleries and Kazeko read MediaStore, so without
 * this the pages only show up after the next full media scan (often a reboot).
 */
object MediaIndex {
    private const val TAG = "MediaIndex"
    private const val PREFS = "media_index"

    /** Bump when existing downloads need indexing again. */
    private const val INDEXED_KEY = "indexed_v1"

    fun scan(
        context: Context,
        paths: List<String>,
    ) {
        if (paths.isEmpty()) return
        MediaScannerConnection.scanFile(context.applicationContext, paths.toTypedArray(), null) { path, uri ->
            if (uri == null && File(path).exists()) Log.w(TAG, "Media scan did not index $path")
        }
    }

    /**
     * Indexes chapters saved by builds that did not index pages (up to 0.1.0), once.
     * Blocking: call it off the main thread.
     */
    fun indexExistingOnce(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(INDEXED_KEY, false)) return
        val root = DownloadPaths.root(context, preferPublic = true)
        if (DownloadPaths.isShared(root)) scan(context, filesIn(root))
        prefs.edit { putBoolean(INDEXED_KEY, true) }
    }

    private fun filesIn(directory: File): List<String> =
        directory
            .walkTopDown()
            .filter { it.isFile }
            .map { it.path }
            .toList()
}
