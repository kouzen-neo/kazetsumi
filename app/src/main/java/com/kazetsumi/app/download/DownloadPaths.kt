package com.kazetsumi.app.download

import android.content.Context
import android.os.Build
import android.os.Environment
import android.util.Log
import com.kazetsumi.app.library.FileNames
import java.io.File

/**
 * Where chapters are saved. By default the phone's shared Download/Kazetsumi folder, visible to
 * galleries and file managers; Android 11+ lets an app create files there without a permission.
 * On older Android, or when that folder cannot be written, the app's own folder
 * (Android/data/com.kazetsumi.app/files/downloads) is used instead.
 */
object DownloadPaths {
    private const val TAG = "DownloadPaths"
    private const val APP_DIR = "downloads"
    private const val PUBLIC_DIR = "Kazetsumi"
    private const val STAGING_DIR = "download-staging"
    private const val APP_ARCHIVE = "download-archive.sqlite3"
    private const val PUBLIC_ARCHIVE = "download-archive-public.sqlite3"

    /** True when this Android version can save to the shared Download folder. */
    val publicFolderSupported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun root(
        context: Context,
        preferPublic: Boolean,
    ): File = publicRoot().takeIf { preferPublic } ?: appRoot(context)

    /**
     * gallery-dl's record of finished pages, so a repeated download skips them. One per folder:
     * after switching folders, chapters already saved in the other one download again.
     */
    fun archive(
        context: Context,
        preferPublic: Boolean,
    ): File = File(context.filesDir, if (preferPublic && publicRoot() != null) PUBLIC_ARCHIVE else APP_ARCHIVE)

    /** True for a folder in shared storage rather than the app's own folders. */
    fun isShared(dir: File): Boolean = dir == publicRoot()

    /** Private temporary folder for PDF downloads so individual pages never reach the gallery. */
    fun stagingDir(
        context: Context,
        id: String,
    ): File = File(File(context.cacheDir, STAGING_DIR), id)

    /**
     * Target PDF path inside [root]: `<site>/<manga>/<chapter>.pdf` with safe, length-capped segments.
     * A path that is [taken] by another chapter gets a number instead of being overwritten.
     */
    fun pdfTarget(
        root: File,
        site: String,
        mangaTitle: String,
        chapterLabel: String,
        taken: (String) -> Boolean = { false },
    ): File = archiveTarget(root, site, mangaTitle, chapterLabel, "pdf", taken)

    /** Target CBZ path inside [root]; same rules as [pdfTarget]. */
    fun cbzTarget(
        root: File,
        site: String,
        mangaTitle: String,
        chapterLabel: String,
        taken: (String) -> Boolean = { false },
    ): File = archiveTarget(root, site, mangaTitle, chapterLabel, "cbz", taken)

    private fun archiveTarget(
        root: File,
        site: String,
        mangaTitle: String,
        chapterLabel: String,
        extension: String,
        taken: (String) -> Boolean,
    ): File {
        val siteDir = FileNames.safe(site, fallback = "manga")
        val mangaDir = FileNames.safe(mangaTitle, fallback = "untitled")
        val folder = File(File(root, siteDir), mangaDir)
        val fileName = FileNames.unique(FileNames.safe(chapterLabel, fallback = "chapter")) { taken(File(folder, "$it.$extension").path) }
        return File(folder, "$fileName.$extension")
    }

    private fun publicRoot(): File? {
        if (!publicFolderSupported) return null
        @Suppress("DEPRECATION") // a plain path is what the engine process needs
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), PUBLIC_DIR)
        if ((dir.isDirectory || dir.mkdirs()) && dir.canWrite()) return dir
        Log.w(TAG, "Cannot write to $dir; using the app folder")
        return null
    }

    private fun appRoot(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, APP_DIR).apply { mkdirs() }
    }
}
