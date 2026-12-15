package com.kazetsumi.app.ui.reader

import android.view.KeyEvent

/**
 * Hands volume key presses from the activity to the reader while it wants them.
 * [handler] gets +1 for volume down (next page) and -1 for volume up (previous page).
 */
object VolumeKeys {
    @Volatile
    var handler: ((Int) -> Unit)? = null

    /** Returns true when the key was used, so the system volume does not change. */
    fun dispatch(event: KeyEvent): Boolean {
        val current = handler ?: return false
        val step =
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> 1
                KeyEvent.KEYCODE_VOLUME_UP -> -1
                else -> return false
            }
        if (event.action == KeyEvent.ACTION_DOWN) current(step)
        return true
    }
}
