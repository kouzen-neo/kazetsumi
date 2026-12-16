package com.kazetsumi.app.ui.reader

import android.view.KeyEvent

/**
 * Hands volume key presses from the activity to the reader while it wants them.
 * [handler] gets +1 for volume down (next page) and -1 for volume up (previous page).
 */
object VolumeKeys {
    @Volatile
    var handler: ((Int) -> Unit)? = null

    /**
     * Turns a page on key down; returns true for both key down and key up while the reader wants
     * the keys, so the system volume does not change.
     */
    fun onKey(
        keyCode: Int,
        pressed: Boolean,
    ): Boolean {
        val current = handler ?: return false
        val step =
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> 1
                KeyEvent.KEYCODE_VOLUME_UP -> -1
                else -> return false
            }
        if (pressed) current(step)
        return true
    }
}
