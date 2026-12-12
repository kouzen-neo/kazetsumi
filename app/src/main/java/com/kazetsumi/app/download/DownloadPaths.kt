package com.kazetsumi.app.download

import android.content.Context
import android.os.Build
import android.os.Environment
import android.util.Log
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
    private const val MAX_SEGMENT_LENGTH = 80
    private val UNSAFE_PATH_CHARS = Regex("""[^A-Za-z0-9 ._-]""")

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

    /** Target PDF path inside [root]: `<site>/<manga>/<chapter>.pdf` with safe, length-capped segments. */
    fun pdfTarget(
        root: File,
        site: String,
        mangaTitle: String,
        chapterLabel: String,
    ): File = archiveTarget(root, site, mangaTitle, chapterLabel, "pdf")

    /** Target CBZ path inside [root]: `<site>/<manga>/<chapter>.cbz` with safe, length-capped segments. */
    fun cbzTarget(
        root: File,
        site: String,
        mangaTitle: String,
        chapterLabel: String,
    ): File = archiveTarget(root, site, mangaTitle, chapterLabel, "cbz")

    private fun archiveTarget(
        root: File,
        site: String,
        mangaTitle: String,
        chapterLabel: String,
        extension: String,
    ): File {
        val siteDir = sanitizeSegment(site, fallback = "manga")
        val mangaDir = sanitizeSegment(mangaTitle, fallback = "untitled")
        val fileName = sanitizeSegment(chapterLabel, fallback = "chapter")
        return File(File(File(root, siteDir), mangaDir), "$fileName.$extension")
    }

    internal fun sanitizeSegment(
        raw: String,
        fallback: String,
    ): String =
        raw
            .trim()
            .replace(UNSAFE_PATH_CHARS, "_")
            .trim('.', ' ', '_')
            .take(MAX_SEGMENT_LENGTH)
            .trimEnd('.', ' ', '_')
            .ifBlank { fallback }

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
