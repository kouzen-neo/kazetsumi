package com.kazetsumi.app.ui.sources

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.sites.PackRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class SourcePackUiState(
    val busy: Boolean = false,
    /** Newest release, once checked. */
    val latest: PackRelease? = null,
    /** Set after a check that found nothing newer. */
    val upToDate: Boolean = false,
    val error: String? = null,
)

/** Install, update and remove of the source pack, shared by Browse and More. */
class SourcePackViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _state = MutableStateFlow(SourcePackUiState(error = container.packs.loadError))
    val state: StateFlow<SourcePackUiState> = _state.asStateFlow()

    /** Installs the newest pack when none is installed or a newer one exists; else reports up to date. */
    fun installOrUpdate() =
        run {
            val latest = container.packs.latest()
            val current = container.packs.pack.value
            if (current != null && !current.builtIn && current.version == latest.version) {
                _state.update { it.copy(latest = latest, upToDate = true) }
                return@run
            }
            container.packs.install(latest)
            _state.update { it.copy(latest = latest) }
        }

    /** Installs a .kzs file the user picked. */
    fun installFile(uri: Uri) =
        run {
            val bytes =
                withContext(Dispatchers.IO) {
                    container.context.contentResolver
                        .openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?: throw IOException("The file could not be opened")
                }
            container.packs.installBytes(bytes)
        }

    fun remove() {
        container.packs.remove()
        _state.update { SourcePackUiState() }
    }

    private fun run(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null, upToDate = false) }
        viewModelScope.launch {
            try {
                block()
                _state.update { it.copy(busy = false) }
            } catch (e: IOException) {
                Log.w(TAG, "Source pack action failed", e)
                _state.update { it.copy(busy = false, error = e.message.orEmpty()) }
            }
        }
    }

    private companion object {
        const val TAG = "SourcePack"
    }
}
