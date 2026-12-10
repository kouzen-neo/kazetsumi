package com.kazetsumi.app.ui.more

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.engine.EngineUpdateResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

    fun clearCookies() = container.cookies.clear()
}
