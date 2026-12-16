package com.kazetsumi.app

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/** Launcher shortcuts (long-press the app icon); set at run time so debug builds get them too. */
object Shortcuts {
    const val EXTRA_TARGET = "com.kazetsumi.app.extra.SHORTCUT"
    const val LIBRARY = "library"
    const val DOWNLOADS = "downloads"
    const val ADD_LINK = "add_link"

    fun publish(context: Context) {
        val shortcuts =
            listOf(
                shortcut(context, LIBRARY, R.string.tab_library, R.drawable.ic_shortcut_library),
                shortcut(context, DOWNLOADS, R.string.tab_downloads, R.drawable.ic_shortcut_downloads),
                shortcut(context, ADD_LINK, R.string.add_link, R.drawable.ic_shortcut_add_link),
            )
        ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
    }

    private fun shortcut(
        context: Context,
        target: String,
        label: Int,
        icon: Int,
    ): ShortcutInfoCompat =
        ShortcutInfoCompat
            .Builder(context, target)
            .setShortLabel(context.getString(label))
            .setIcon(IconCompat.createWithResource(context, icon))
            .setIntent(
                Intent(context, MainActivity::class.java)
                    .setAction(Intent.ACTION_VIEW)
                    .putExtra(EXTRA_TARGET, target)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            ).build()
}
