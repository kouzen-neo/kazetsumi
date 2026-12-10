package com.kazetsumi.app.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How long an Undo message may wait for an answer before the change becomes final. */
private const val UNDO_TIMEOUT_MS = 10_000L

/**
 * Short messages at the bottom of the app (snackbars instead of toasts).
 * Runs in the app scope so an Undo still resolves when the screen that asked for it has closed.
 */
class AppMessages(
    val host: SnackbarHostState,
    private val scope: CoroutineScope,
) {
    fun show(text: String) {
        scope.launch { host.showSnackbar(text, withDismissAction = false, duration = SnackbarDuration.Short) }
    }

    /**
     * Shows [text] with an Undo button. [onUndo] runs if it is pressed; otherwise [onFinal] runs,
     * also when the message never reaches the screen (for example after the activity closed).
     */
    fun showUndo(
        text: String,
        undoLabel: String,
        onUndo: suspend () -> Unit,
        onFinal: suspend () -> Unit,
    ) {
        scope.launch {
            val result =
                withTimeoutOrNull(UNDO_TIMEOUT_MS) {
                    host.showSnackbar(text, actionLabel = undoLabel, duration = SnackbarDuration.Short)
                }
            if (result == SnackbarResult.ActionPerformed) onUndo() else onFinal()
        }
    }
}

val LocalAppMessages = staticCompositionLocalOf<AppMessages> { error("AppMessages not provided") }
