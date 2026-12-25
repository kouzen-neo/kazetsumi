package com.kazetsumi.app.ui.manga

import android.content.ActivityNotFoundException
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.PdfQuality
import com.kazetsumi.app.share.ExportFormat
import com.kazetsumi.app.share.SaveActions
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.appContainer
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.Serializable

private const val TAG = "ChapterSaver"

/** Where the folder picker opens: the app's folder in Download, since Android does not allow picking Download itself. */
private val START_FOLDER: Uri =
    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download/Kazetsumi")

/** What to write once the file manager returns; survives the app being closed behind the picker. */
private data class PendingSave(
    val chapterUrls: ArrayList<String>,
    val format: ExportFormat,
) : Serializable

/** Saves downloaded chapters where the user picks in the system file manager. */
class ChapterSaver(
    private val onSave: (List<LibraryChapter>, ExportFormat, Boolean) -> Unit,
) {
    /** One file per chapter: asks for a file name for a single chapter, for a folder otherwise. */
    fun save(
        oldestFirst: List<LibraryChapter>,
        format: ExportFormat,
    ) = onSave(oldestFirst, format, false)

    /** All chapters in one file. */
    fun saveMerged(
        oldestFirst: List<LibraryChapter>,
        format: ExportFormat,
    ) = onSave(oldestFirst, format, true)
}

@Composable
fun rememberChapterSaver(seriesTitle: String): ChapterSaver {
    val container = appContainer()
    val messages = LocalAppMessages.current
    val resources = LocalResources.current
    var pending by rememberSaveable { mutableStateOf<PendingSave?>(null) }

    // Runs in the app scope: a large volume keeps saving after the page is closed.
    fun write(
        target: Uri?,
        save: suspend (Uri, List<LibraryChapter>, PendingSave, PdfQuality) -> String,
    ) {
        val request = pending
        pending = null
        if (target == null || request == null) return
        val chapters = request.chapterUrls.mapNotNull(container.library::findChapter)
        if (chapters.isEmpty()) return
        val quality = PdfQuality.fromSetting(container.settings.pdfQuality.value)
        messages.show(resources.getString(R.string.saving))
        container.appScope.launch {
            try {
                messages.show(save(target, chapters, request, quality))
            } catch (e: IOException) {
                Log.w(TAG, "Saving ${chapters.size} chapters failed", e)
                messages.show(resources.getString(R.string.save_failed, e.message.orEmpty()))
            }
        }
    }

    val filePickers =
        ExportFormat.entries.associateWith { format ->
            rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
                write(uri) { target, chapters, request, quality ->
                    val name = SaveActions.saveFile(container.context, chapters, request.format, quality, target)
                    if (name.isEmpty()) resources.getString(R.string.saved) else resources.getString(R.string.saved_as, name)
                }
            }
        }
    val folderPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            write(uri) { folder, chapters, request, quality ->
                SaveActions.saveToFolder(container.context, chapters, seriesTitle, request.format, quality, folder)
                resources.getQuantityString(R.plurals.files_saved, chapters.size, chapters.size)
            }
        }

    fun <T> pick(
        launcher: ActivityResultLauncher<T>,
        input: T,
    ) = try {
        launcher.launch(input)
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "This device has no file manager to pick a place with", e)
        pending = null
        messages.show(resources.getString(R.string.no_file_manager))
    }

    return ChapterSaver { chapters, format, merged ->
        if (chapters.isEmpty()) return@ChapterSaver
        pending = PendingSave(ArrayList(chapters.map { it.url }), format)
        val single = chapters.singleOrNull()
        when {
            single != null -> pick(filePickers.getValue(format), SaveActions.chapterFileName(seriesTitle, single, format))
            merged -> pick(filePickers.getValue(format), SaveActions.volumeFileName(seriesTitle, chapters.size, format))
            else -> pick(folderPicker, START_FOLDER)
        }
    }
}
