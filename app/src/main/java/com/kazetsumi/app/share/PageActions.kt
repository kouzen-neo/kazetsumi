package com.kazetsumi.app.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.OutputStream

/** Share, save, or keep a single reader page. */
object PageActions {
    private const val JPEG_QUALITY = 92
    private const val MIME = "image/jpeg"
    private const val ALBUM = "Kazetsumi"
    private const val MAX_NAME_LENGTH = 80

    /** Opens the share sheet with [bitmap] as a JPEG named after [name]. */
    suspend fun share(
        context: Context,
        bitmap: Bitmap,
        name: String,
    ) {
        val file = File(File(context.cacheDir, "exports").apply { mkdirs() }, "${safe(name)}.jpg")
        writeJpeg(bitmap, file)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent =
            Intent(Intent.ACTION_SEND)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .setType(MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Saves [bitmap] to Pictures/Kazetsumi (the app's own Pictures folder before Android 10). */
    suspend fun saveToPictures(
        context: Context,
        bitmap: Bitmap,
        name: String,
    ) = withContext(Dispatchers.IO) {
        val fileName = "${safe(name)}.jpg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values =
                ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, MIME)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
                }
            val resolver = context.contentResolver
            val uri =
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("Could not create $fileName in Pictures")
            val stream = resolver.openOutputStream(uri) ?: throw IOException("Could not write $fileName")
            stream.use { compress(bitmap, it) }
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), ALBUM).apply { mkdirs() }
            val file = File(dir, fileName)
            writeJpeg(bitmap, file)
            MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf(MIME), null)
        }
    }

    /** Stores [bitmap] as the Library cover for [mangaKey]; returns its file URI string. */
    suspend fun saveCover(
        context: Context,
        bitmap: Bitmap,
        mangaKey: String,
    ): String {
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        // A new name each time, so image caches do not show the old cover.
        val file = File(dir, "${mangaKey.hashCode().toUInt()}-${System.currentTimeMillis()}.jpg")
        dir.listFiles { f -> f.name.startsWith("${mangaKey.hashCode().toUInt()}-") }?.forEach { it.delete() }
        writeJpeg(bitmap, file)
        return Uri.fromFile(file).toString()
    }

    private suspend fun writeJpeg(
        bitmap: Bitmap,
        file: File,
    ) = withContext(Dispatchers.IO) {
        file.outputStream().use { compress(bitmap, it) }
    }

    private fun compress(
        bitmap: Bitmap,
        out: OutputStream,
    ) {
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) throw IOException("Could not encode the page")
    }

    private fun safe(name: String) = name.replace(Regex("[^A-Za-z0-9 ._-]"), "_").take(MAX_NAME_LENGTH).ifBlank { "page" }
}
