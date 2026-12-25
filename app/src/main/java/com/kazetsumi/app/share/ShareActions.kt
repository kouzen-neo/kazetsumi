package com.kazetsumi.app.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.kazetsumi.app.library.LibraryChapter
import java.io.File
import java.io.IOException

/** Hands the pages of a downloaded chapter to another app. */
object ShareActions {
    private const val TAG = "ShareActions"

    /** Optional metadata extras passed on share intents; apps that do not read them ignore them. */
    private const val EXTRA_SERIES_TITLE = "com.kzkt.extra.SERIES_TITLE"
    private const val EXTRA_CHAPTER_TITLE = "com.kzkt.extra.CHAPTER_TITLE"
    private const val EXTRA_COVER_URL = "com.kzkt.extra.COVER_URL"
    private const val EXTRA_SOURCE_LANGUAGE = "com.kzkt.extra.SOURCE_LANGUAGE"

    /** Kazeko release and debug builds; the release build is preferred. */
    private val KAZEKO_PACKAGES = listOf("com.kzkt.app", "com.kzkt.app.debug")

    fun isKazekoInstalled(context: Context): Boolean = installedKazeko(context) != null

    /**
     * Sends the chapter's pages to Kazeko when it is installed, else to an app the user picks. The
     * manga title, chapter label, cover URL, and source language go along as optional extras.
     */
    suspend fun sendPages(
        context: Context,
        chapter: LibraryChapter,
        seriesTitle: String,
        coverUrl: String?,
    ) {
        val uris = ArrayList(ChapterPages.files(context, chapter).map { uri(context, it) })
        if (uris.isEmpty()) throw IOException("No readable pages")
        val intent =
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                clipData = clip(uris)
                putExtra(EXTRA_SERIES_TITLE, seriesTitle)
                putExtra(EXTRA_CHAPTER_TITLE, chapter.label)
                coverUrl?.let { putExtra(EXTRA_COVER_URL, it) }
                chapter.language.takeIf { it.isNotBlank() }?.let { putExtra(EXTRA_SOURCE_LANGUAGE, it) }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        val kazeko = installedKazeko(context)
        val target = if (kazeko != null) intent.setPackage(kazeko) else Intent.createChooser(intent, null)
        context.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun installedKazeko(context: Context): String? =
        KAZEKO_PACKAGES.firstOrNull { name ->
            try {
                context.packageManager.getPackageInfo(name, 0)
                true
            } catch (e: PackageManager.NameNotFoundException) {
                Log.d(TAG, "$name not installed")
                false
            }
        }

    private fun uri(
        context: Context,
        file: File,
    ): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    private fun clip(uris: List<Uri>): ClipData {
        val clip = ClipData.newRawUri(null, uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        return clip
    }
}
