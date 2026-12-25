package com.kazetsumi.app.ui.more

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.download.DownloadPaths
import com.kazetsumi.app.library.LibraryUpdates
import com.kazetsumi.app.settings.Settings
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.SettingsActionRow
import com.kazetsumi.app.ui.components.SettingsGroup
import com.kazetsumi.app.ui.components.SettingsRow
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.sources.SourcesGroup
import com.kazetsumi.app.ui.theme.Palette
import com.kazetsumi.app.ui.theme.ThemeMode
import com.kazetsumi.app.ui.theme.wallpaperColorsSupported

@Composable
internal fun AppearanceSection() {
    val settings = appContainer().settings
    val mode by settings.themeMode.flow.collectAsStateWithLifecycle()
    val palette by settings.palette.flow.collectAsStateWithLifecycle()
    val themes =
        listOf(
            ThemeMode.SYSTEM to R.string.theme_system,
            ThemeMode.LIGHT to R.string.theme_light,
            ThemeMode.DARK to R.string.theme_dark,
        )
    val palettes =
        listOfNotNull(
            Palette.MONOCHROME to R.string.palette_monochrome,
            (Palette.WALLPAPER to R.string.palette_wallpaper).takeIf { wallpaperColorsSupported },
        )
    SettingsGroup(
        null,
        listOf(
            {
                ChoiceRow(
                    Icons.Rounded.DarkMode,
                    R.string.theme_title,
                    themes.map {
                        it.first.name to stringResource(it.second)
                    },
                    mode,
                    settings.themeMode,
                )
            },
            {
                ChoiceRow(
                    Icons.Rounded.Palette,
                    R.string.palette_title,
                    palettes.map {
                        it.first.name to stringResource(it.second)
                    },
                    palette,
                    settings.palette,
                )
            },
            { SwitchRow(Icons.Rounded.Contrast, R.string.pure_black_title, R.string.pure_black_summary, settings.pureBlack) },
        ),
    )
}

/** New-chapter checks and what happens to chapters afterwards. */
@Composable
internal fun LibrarySection() {
    val settings = appContainer().settings
    val context = LocalContext.current
    SettingsGroup(
        null,
        listOf(
            {
                SwitchRow(
                    Icons.Rounded.NotificationsActive,
                    R.string.check_updates_title,
                    R.string.check_updates_summary,
                    settings.checkUpdates,
                    onChanged = { LibraryUpdates.syncSchedule(context, it, settings.wifiOnly.value) },
                )
            },
            {
                SwitchRow(
                    Icons.Rounded.DownloadForOffline,
                    R.string.auto_download_title,
                    R.string.auto_download_summary,
                    settings.autoDownload,
                )
            },
            {
                SwitchRow(
                    Icons.Rounded.AutoDelete,
                    R.string.delete_after_reading_title,
                    R.string.delete_after_reading_summary,
                    settings.deleteAfterReading,
                )
            },
        ),
    )
}

/** Where, how, and when chapters are saved. */
@Composable
internal fun DownloadsSection() {
    val settings = appContainer().settings
    val context = LocalContext.current
    val saveToDownloads by settings.saveToDownloads.flow.collectAsStateWithLifecycle()
    val format by settings.downloadFormat.flow.collectAsStateWithLifecycle()
    val pdfQuality by settings.pdfQuality.flow.collectAsStateWithLifecycle()
    val parallel by settings.parallelDownloads.flow.collectAsStateWithLifecycle()
    val formats =
        listOf(
            Settings.FORMAT_IMAGES to stringResource(R.string.format_images),
            Settings.FORMAT_PDF to stringResource(R.string.format_pdf),
            Settings.FORMAT_CBZ to stringResource(R.string.format_cbz),
        )
    val pdfQualities =
        listOf(
            Settings.PDF_ORIGINAL to stringResource(R.string.pdf_quality_original),
            Settings.PDF_BALANCED to stringResource(R.string.pdf_quality_balanced),
            Settings.PDF_COMPACT to stringResource(R.string.pdf_quality_compact),
        )
    SettingsGroup(
        null,
        listOfNotNull(
            {
                ChoiceRow(
                    Icons.Rounded.PictureAsPdf,
                    R.string.download_format_title,
                    formats,
                    format,
                    settings.downloadFormat,
                    summary = R.string.download_format_summary,
                )
            },
            {
                ChoiceRow(
                    Icons.Rounded.HighQuality,
                    R.string.pdf_quality_title,
                    pdfQualities,
                    pdfQuality,
                    settings.pdfQuality,
                    summary = R.string.pdf_quality_summary,
                )
            },
            {
                ChoiceRow(
                    Icons.Rounded.Speed,
                    R.string.parallel_downloads_title,
                    PARALLEL_CHOICES,
                    parallel,
                    settings.parallelDownloads,
                    summary = R.string.parallel_downloads_summary,
                )
            },
            {
                SwitchRow(
                    Icons.Rounded.Wifi,
                    R.string.wifi_only_title,
                    R.string.wifi_only_summary,
                    settings.wifiOnly,
                    onChanged = { LibraryUpdates.syncSchedule(context, settings.checkUpdates.value, it) },
                )
            },
            saveToDownloadsRow().takeIf { DownloadPaths.publicFolderSupported },
            {
                SettingsRow(
                    Icons.Rounded.Storage,
                    stringResource(R.string.download_folder_title),
                    summary = DownloadPaths.root(context, saveToDownloads).path,
                )
            },
        ),
    )
}

private fun saveToDownloadsRow(): @Composable () -> Unit =
    {
        SwitchRow(
            Icons.Rounded.Folder,
            R.string.save_to_downloads_title,
            R.string.save_to_downloads_summary,
            appContainer().settings.saveToDownloads,
        )
    }

private val PARALLEL_CHOICES = listOf("1" to "1", "2" to "2", "3" to "3")

/** Short labels for chapter languages, as readers know them. */
private val LANGUAGE_LABELS = mapOf("en" to "EN", "ja" to "JP", "ko" to "KR", "zh" to "CN")

/** What Browse shows, and the source pack it comes from. */
@Composable
internal fun BrowseSection() {
    val settings = appContainer().settings
    val language by settings.language.flow.collectAsStateWithLifecycle()
    val languages =
        Settings.CHAPTER_LANGUAGES.map { code ->
            code to if (code.isEmpty()) stringResource(R.string.language_all_short) else LANGUAGE_LABELS.getValue(code)
        }
    SettingsGroup(
        null,
        listOf(
            { ChoiceRow(Icons.Rounded.Translate, R.string.language_title, languages, language, settings.language) },
            { SwitchRow(Icons.Rounded.VisibilityOff, R.string.adult_title, R.string.adult_summary, settings.showAdult) },
        ),
    )
    SourcesGroup()
}

/** Ways around blocks, and the in-app browser. */
@Composable
internal fun NetworkSection(viewModel: MoreViewModel) {
    val settings = appContainer().settings
    val messages = LocalAppMessages.current
    val cookiesCleared = stringResource(R.string.cookies_cleared)
    SettingsGroup(
        null,
        listOf(
            { SwitchRow(Icons.Rounded.Dns, R.string.doh_title, R.string.doh_summary, settings.useDoh) },
            { SwitchRow(Icons.Rounded.Public, R.string.browser_doh_title, R.string.browser_doh_summary, settings.browserDoh) },
            { SwitchRow(Icons.Rounded.Block, R.string.block_ads_title, R.string.block_ads_summary, settings.blockAds) },
            {
                SettingsActionRow(
                    Icons.Rounded.Cookie,
                    stringResource(R.string.clear_cookies_title),
                    onClick = {
                        viewModel.clearCookies()
                        messages.show(cookiesCleared)
                    },
                    summary = stringResource(R.string.clear_cookies_summary),
                )
            },
        ),
    )
}
