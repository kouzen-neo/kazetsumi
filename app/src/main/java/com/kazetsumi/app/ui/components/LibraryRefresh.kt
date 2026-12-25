package com.kazetsumi.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryUpdates
import kotlinx.coroutines.launch

/** A check of bookmarked manga for new chapters, started by the user. */
class LibraryRefresh(
    val running: Boolean,
    val start: () -> Unit,
)

/** Runs the check and says what it found. */
@Composable
fun rememberLibraryRefresh(): LibraryRefresh {
    val container = appContainer()
    val messages = LocalAppMessages.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    return LibraryRefresh(running) {
        if (running) return@LibraryRefresh
        running = true
        scope.launch {
            val found = LibraryUpdates.refreshAll(container)
            running = false
            messages.show(
                if (found > 0) {
                    resources.getQuantityString(R.plurals.updates_found, found, found)
                } else {
                    resources.getString(R.string.updates_none)
                },
            )
        }
    }
}
