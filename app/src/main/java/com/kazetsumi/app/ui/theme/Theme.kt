package com.kazetsumi.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Light or dark, or following the system. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Where the colors come from. Monochrome is the default. */
enum class Palette { MONOCHROME, WALLPAPER }

val wallpaperColorsSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

// Neutral greys with a faint cool cast.
private val MonochromeDark =
    darkColorScheme(
        primary = Color(0xFFC8C8D2),
        onPrimary = Color(0xFF141418),
        primaryContainer = Color(0xFF2F2F38),
        onPrimaryContainer = Color(0xFFE5E5EB),
        secondary = Color(0xFFB4B4BE),
        onSecondary = Color(0xFF141418),
        secondaryContainer = Color(0xFF292931),
        onSecondaryContainer = Color(0xFFDFDFE6),
        tertiary = Color(0xFF9E9EA8),
        onTertiary = Color(0xFF141418),
        tertiaryContainer = Color(0xFF26262E),
        onTertiaryContainer = Color(0xFFDDDDE4),
        background = Color(0xFF111114),
        onBackground = Color(0xFFE4E4EA),
        surface = Color(0xFF111114),
        onSurface = Color(0xFFE4E4EA),
        surfaceVariant = Color(0xFF25252C),
        onSurfaceVariant = Color(0xFF9A9AA4),
        surfaceContainerLowest = Color(0xFF0C0C0F),
        surfaceContainerLow = Color(0xFF19191E),
        surfaceContainer = Color(0xFF202026),
        surfaceContainerHigh = Color(0xFF27272E),
        surfaceContainerHighest = Color(0xFF32323B),
        outline = Color(0xFF565660),
        outlineVariant = Color(0xFF303038),
        inverseSurface = Color(0xFFEAEAEF),
        inverseOnSurface = Color(0xFF16161A),
        inversePrimary = Color(0xFF2C2C34),
        error = Color(0xFFE57373),
        onError = Color(0xFF1F0B0B),
        errorContainer = Color(0xFF341C1E),
        onErrorContainer = Color(0xFFF2B8B5),
        surfaceTint = Color.Transparent,
    )

private val MonochromeLight =
    lightColorScheme(
        primary = Color(0xFF2C2C34),
        onPrimary = Color(0xFFFAFAFC),
        primaryContainer = Color(0xFFE0E0E8),
        onPrimaryContainer = Color(0xFF1A1A20),
        secondary = Color(0xFF4A4A54),
        onSecondary = Color(0xFFFAFAFC),
        secondaryContainer = Color(0xFFE2E2EA),
        onSecondaryContainer = Color(0xFF1A1A20),
        tertiary = Color(0xFF686872),
        onTertiary = Color(0xFFFAFAFC),
        tertiaryContainer = Color(0xFFE8E8F0),
        onTertiaryContainer = Color(0xFF222228),
        background = Color(0xFFFAFAFC),
        onBackground = Color(0xFF1A1A20),
        surface = Color(0xFFFAFAFC),
        onSurface = Color(0xFF1A1A20),
        surfaceVariant = Color(0xFFEAEAF0),
        onSurfaceVariant = Color(0xFF686872),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1F1F5),
        surfaceContainer = Color(0xFFEBEBF0),
        surfaceContainerHigh = Color(0xFFE4E4EB),
        surfaceContainerHighest = Color(0xFFDCDCE4),
        outline = Color(0xFFA8A8B2),
        outlineVariant = Color(0xFFD8D8E0),
        inverseSurface = Color(0xFF202026),
        inverseOnSurface = Color(0xFFF4F4F8),
        inversePrimary = Color(0xFFC8C8D2),
        error = Color(0xFFC93B32),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFCE8E6),
        onErrorContainer = Color(0xFF8C241E),
        surfaceTint = Color.Transparent,
    )

/** Black background and surface for OLED screens; cards keep their lifted greys. */
private fun ColorScheme.pureBlack(): ColorScheme = copy(background = Color.Black, surface = Color.Black)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KazetsumiTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    palette: Palette = Palette.MONOCHROME,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark =
        when (mode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    val context = LocalContext.current
    val base =
        when {
            palette == Palette.WALLPAPER && wallpaperColorsSupported ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            else -> if (dark) MonochromeDark else MonochromeLight
        }
    MaterialTheme(
        colorScheme = if (dark && pureBlack) base.pureBlack() else base,
        typography = AppTypography,
        shapes = AppShapes,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
