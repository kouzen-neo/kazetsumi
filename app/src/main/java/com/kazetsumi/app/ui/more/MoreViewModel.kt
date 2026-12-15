package com.kazetsumi.app.ui.more

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.BuildConfig
import com.kazetsumi.app.engine.AppUpdateResult
import com.kazetsumi.app.engine.EngineUpdateResult
import com.kazetsumi.app.library.BackupFile
import com.kazetsumi.app.library.LibraryBackup
import com.kazetsumi.app.library.LibraryUpdates
import com.kazetsumi.app.library.RestoreResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class EngineInfo(
    val galleryDl: String,
    val python: String,
    val hasUpdate: Boolean,
)

data class MoreState(
    val engine: EngineInfo? = null,
    val updating: Boolean = false,
    val updateResult: EngineUpdateResult? = null,
    val engineError: String? = null,
    val checkingAppUpdate: Boolean = false,
    val appUpdateResult: AppUpdateResult? = null,
)

class MoreViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _state = MutableStateFlow(MoreState())
    val state: StateFlow<MoreState> = _state.asStateFlow()

    init {
        refresh()
    }

    private fun refresh() =
        viewModelScope.launch {
            try {
                val home = container.engine.engineHome()
                val running = container.engine.runningVersion() ?: home.galleryDl
                _state.update { it.copy(engine = EngineInfo(running, home.python, container.updater.overlay() != null)) }
            } catch (e: IOException) {
                _state.update { it.copy(engineError = e.message.orEmpty()) }
            }
        }

    fun updateEngine() {
        val current = _state.value.engine?.galleryDl ?: return
        _state.update { it.copy(updating = true, updateResult = null) }
        viewModelScope.launch {
            val result = container.updater.update(current)
            _state.update { it.copy(updating = false, updateResult = result) }
            refresh()
        }
    }

    fun removeUpdate() {
        container.updater.removeUpdate()
        _state.update { it.copy(updateResult = null) }
        refresh()
    }

    fun checkAppUpdate() {
        _state.update { it.copy(checkingAppUpdate = true, appUpdateResult = null) }
        viewModelScope.launch {
            val result = container.appUpdater.check()
            _state.update { it.copy(checkingAppUpdate = false, appUpdateResult = result) }
        }
    }

    fun clearCookies() = container.cookies.clear()

    /** Writes the Library, read history, and settings to [uri]; throws [IOException] when it cannot. */
    suspend fun backUp(uri: Uri) {
        val backup =
            BackupFile(
                format = LibraryBackup.FORMAT,
                version = LibraryBackup.VERSION,
                createdAt = System.currentTimeMillis(),
                appVersion = BuildConfig.VERSION_NAME,
                manga = container.library.manga.value,
                readUrls = container.library.readUrls.value,
                settings = container.settings.exportValues(),
            )
        val json = LibraryBackup.encode(backup)
        withContext(Dispatchers.IO) {
            val stream = container.context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Could not open $uri")
            stream.bufferedWriter().use { it.write(json) }
        }
        Log.i(TAG, "Backup written: ${backup.manga.size} manga")
    }

    /** Merges the backup at [uri] into the Library and applies its settings; throws [IOException] when it cannot. */
    suspend fun restore(uri: Uri): RestoreResult {
        val json =
            withContext(Dispatchers.IO) {
                val stream = container.context.contentResolver.openInputStream(uri) ?: throw IOException("Could not open $uri")
                stream.bufferedReader().use { it.readText() }
            }
        val backup = LibraryBackup.decode(json)
        val result = container.library.restoreBackup(backup)
        container.settings.importValues(backup.settings)
        LibraryUpdates.syncSchedule(container.context, container.settings.checkUpdates.value, container.settings.wifiOnly.value)
        Log.i(TAG, "Backup restored: ${result.manga} manga, ${result.chapters} chapters added")
        return result
    }

    private companion object {
        const val TAG = "More"
    }
}
