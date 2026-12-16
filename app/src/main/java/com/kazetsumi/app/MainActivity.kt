package com.kazetsumi.app

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.ui.AppRoot
import com.kazetsumi.app.ui.reader.VolumeKeys
import com.kazetsumi.app.ui.theme.KazetsumiTheme
import com.kazetsumi.app.ui.theme.Palette
import com.kazetsumi.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** A link shared from another app, waiting to be opened as a chapter list. */
    private val sharedUrl = MutableStateFlow<String?>(null)

    /** A launcher shortcut target ([Shortcuts]) waiting to be opened. */
    private val shortcut = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShare(intent)
        val settings = (application as KazetsumiApplication).container.settings
        setContent {
            val mode by settings.themeMode.flow.collectAsStateWithLifecycle()
            val palette by settings.palette.flow.collectAsStateWithLifecycle()
            val pureBlack by settings.pureBlack.flow.collectAsStateWithLifecycle()
            KazetsumiTheme(
                mode = enumOrDefault(mode, ThemeMode.SYSTEM),
                palette = enumOrDefault(palette, Palette.MONOCHROME),
                pureBlack = pureBlack,
            ) {
                AppRoot(
                    sharedUrl,
                    onSharedUrlHandled = { sharedUrl.value = null },
                    shortcut = shortcut,
                    onShortcutHandled = { shortcut.value = null },
                )
            }
        }
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean = VolumeKeys.onKey(keyCode, pressed = true) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean = VolumeKeys.onKey(keyCode, pressed = false) || super.onKeyUp(keyCode, event)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        intent?.getStringExtra(Shortcuts.EXTRA_TARGET)?.let { shortcut.value = it }
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        sharedUrl.value = URL_PATTERN.find(text)?.value
    }

    private companion object {
        val URL_PATTERN = Regex("https?://\\S+")
    }
}

/** Parses a stored enum name, falling back to [default] for unknown or old values. */
inline fun <reified E : Enum<E>> enumOrDefault(
    name: String,
    default: E,
): E = enumValues<E>().firstOrNull { it.name == name } ?: default
