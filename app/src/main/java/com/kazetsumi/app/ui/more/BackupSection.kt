package com.kazetsumi.app.ui.more

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryBackup
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.SettingsActionRow
import com.kazetsumi.app.ui.components.SettingsGroup
import kotlinx.coroutines.launch
import java.io.IOException

private const val TAG = "BackupSection"

/** Back up and restore the Library and settings through a JSON file the user picks. */
@Composable
internal fun BackupSection(viewModel: MoreViewModel) {
    val messages = LocalAppMessages.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val backUp =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(LibraryBackup.MIME_TYPE)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                try {
                    viewModel.backUp(uri)
                    messages.show(resources.getString(R.string.backup_done))
                } catch (e: IOException) {
                    Log.w(TAG, "Backup failed", e)
                    messages.show(resources.getString(R.string.backup_failed, e.message.orEmpty()))
                }
            }
        }
    val restore =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                try {
                    val result = viewModel.restore(uri)
                    messages.show(resources.getString(R.string.restore_done, result.manga, result.chapters))
                } catch (e: IOException) {
                    Log.w(TAG, "Restore failed", e)
                    messages.show(resources.getString(R.string.restore_failed, e.message.orEmpty()))
                }
            }
        }
    SettingsGroup(
        null,
        listOf(
            {
                SettingsActionRow(
                    Icons.Rounded.Backup,
                    stringResource(R.string.backup_title),
                    onClick = { backUp.launch(LibraryBackup.fileName(System.currentTimeMillis())) },
                    summary = stringResource(R.string.backup_summary),
                )
            },
            {
                SettingsActionRow(
                    Icons.Rounded.Restore,
                    stringResource(R.string.restore_title),
                    onClick = { restore.launch(arrayOf(LibraryBackup.MIME_TYPE, "application/octet-stream")) },
                    summary = stringResource(R.string.restore_summary),
                )
            },
        ),
    )
}
