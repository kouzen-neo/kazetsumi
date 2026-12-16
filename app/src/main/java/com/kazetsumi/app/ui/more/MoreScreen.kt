package com.kazetsumi.app.ui.more

import android.content.Intent
import android.text.format.Formatter
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.BuildConfig
import com.kazetsumi.app.R
import com.kazetsumi.app.download.DownloadPaths
import com.kazetsumi.app.engine.AppUpdateResult
import com.kazetsumi.app.engine.EngineUpdateResult
import com.kazetsumi.app.library.LibraryBackup
import com.kazetsumi.app.library.LibraryUpdates
import com.kazetsumi.app.library.StorageUsage
import com.kazetsumi.app.settings.BooleanSetting
import com.kazetsumi.app.settings.Settings
import com.kazetsumi.app.settings.StringSetting
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.ScreenHeader
import com.kazetsumi.app.ui.components.SegmentedChoice
import com.kazetsumi.app.ui.components.SettingsActionRow
import com.kazetsumi.app.ui.components.SettingsGroup
import com.kazetsumi.app.ui.components.SettingsRow
import com.kazetsumi.app.ui.components.SettingsSwitchRow
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.sources.SourcesGroup
import com.kazetsumi.app.ui.theme.Dimens
import com.kazetsumi.app.ui.theme.Palette
import com.kazetsumi.app.ui.theme.ThemeMode
import com.kazetsumi.app.ui.theme.wallpaperColorsSupported
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private const val TAG = "MoreScreen"

/** Settings and app info as grouped blocks. */
@Composable
fun MoreScreen(onSupportedSites: () -> Unit) {
    val container = appContainer()
    val settings = container.settings
    val viewModel = appViewModel { MoreViewModel(it) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val messages = LocalAppMessages.current
    val cookiesCleared = stringResource(R.string.cookies_cleared)

    Scaffold(topBar = { ScreenHeader(title = stringResource(R.string.tab_more)) }) { padding ->
        LazyColumn(
            contentPadding = screenContentPadding(padding, bottom = Dimens.NavBarClearance, extraTop = Dimens.SpaceS),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXl),
        ) {
            item { AppearanceGroup() }
            item {
                SettingsGroup(
                    stringResource(R.string.section_network),
                    listOf(
                        { SwitchRow(Icons.Rounded.Dns, R.string.doh_title, R.string.doh_summary, settings.useDoh) },
                        { SwitchRow(Icons.Rounded.Public, R.string.browser_doh_title, R.string.browser_doh_summary, settings.browserDoh) },
                        { SwitchRow(Icons.Rounded.Wifi, R.string.wifi_only_title, R.string.wifi_only_summary, settings.wifiOnly) },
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
            item { ContentGroup() }
            item { BackupGroup(viewModel) }
            item { StatisticsGroup() }
            item { SourcesGroup() }
            item { EngineGroup(state, viewModel, onSupportedSites) }
            item { AboutGroup(state, viewModel) }
        }
    }
}

@Composable
private fun AppearanceGroup() {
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
        stringResource(R.string.section_appearance),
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

@Composable
private fun ContentGroup() {
    val container = appContainer()
    val settings = container.settings
    val context = LocalContext.current
    val language by settings.language.flow.collectAsStateWithLifecycle()
    val downloadFormat by settings.downloadFormat.flow.collectAsStateWithLifecycle()
    val pdfQuality by settings.pdfQuality.flow.collectAsStateWithLifecycle()
    val parallelDownloads by settings.parallelDownloads.flow.collectAsStateWithLifecycle()
    val checkUpdates by settings.checkUpdates.flow.collectAsStateWithLifecycle()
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
    val parallelChoices = listOf("1" to "1", "2" to "2", "3" to "3")
    val languages =
        Settings.CHAPTER_LANGUAGES.map { code ->
            code to if (code.isEmpty()) stringResource(R.string.language_all_short) else LANGUAGE_LABELS.getValue(code)
        }
    val rows =
        buildList<@Composable () -> Unit> {
            add { SwitchRow(Icons.Rounded.VisibilityOff, R.string.adult_title, R.string.adult_summary, settings.showAdult) }
            add { SwitchRow(Icons.Rounded.Block, R.string.block_ads_title, R.string.block_ads_summary, settings.blockAds) }
            if (DownloadPaths.publicFolderSupported) {
                add {
                    SwitchRow(
                        Icons.Rounded.Folder,
                        R.string.save_to_downloads_title,
                        R.string.save_to_downloads_summary,
                        settings.saveToDownloads,
                    )
                }
            }
            add {
                ChoiceRow(
                    Icons.Rounded.PictureAsPdf,
                    R.string.download_format_title,
                    formats,
                    downloadFormat,
                    settings.downloadFormat,
                    summary = R.string.download_format_summary,
                )
            }
            add {
                ChoiceRow(
                    Icons.Rounded.HighQuality,
                    R.string.pdf_quality_title,
                    pdfQualities,
                    pdfQuality,
                    settings.pdfQuality,
                    summary = R.string.pdf_quality_summary,
                )
            }
            add {
                ChoiceRow(
                    Icons.Rounded.Speed,
                    R.string.parallel_downloads_title,
                    parallelChoices,
                    parallelDownloads,
                    settings.parallelDownloads,
                    summary = R.string.parallel_downloads_summary,
                )
            }
            add {
                SettingsSwitchRow(
                    Icons.Rounded.NotificationsActive,
                    stringResource(R.string.check_updates_title),
                    checkUpdates,
                    onCheckedChange = { enabled ->
                        settings.checkUpdates.set(enabled)
                        LibraryUpdates.syncSchedule(context, enabled, settings.wifiOnly.value)
                    },
                    summary = stringResource(R.string.check_updates_summary),
                )
            }
            add {
                SwitchRow(
                    Icons.Rounded.DownloadForOffline,
                    R.string.auto_download_title,
                    R.string.auto_download_summary,
                    settings.autoDownload,
                )
            }
            add {
                SwitchRow(
                    Icons.Rounded.AutoDelete,
                    R.string.delete_after_reading_title,
                    R.string.delete_after_reading_summary,
                    settings.deleteAfterReading,
                )
            }
            add { ChoiceRow(Icons.Rounded.Translate, R.string.language_title, languages, language, settings.language) }
        }
    SettingsGroup(stringResource(R.string.section_content), rows)
}

/** Totals over the Library: titles, chapters, pages, reading, and storage. */
@Composable
private fun StatisticsGroup() {
    val container = appContainer()
    val context = LocalContext.current
    val manga by container.library.manga.collectAsStateWithLifecycle()
    val readUrls by container.library.readUrls.collectAsStateWithLifecycle()
    val chapters = manga.flatMap { it.chapters }
    val size by produceState(0L, chapters) {
        value = withContext(Dispatchers.IO) { StorageUsage.bytes(chapters) }
    }
    val rows =
        listOf(
            Triple(Icons.Rounded.CollectionsBookmark, R.string.stats_manga, manga.size.toString()),
            Triple(Icons.Rounded.Download, R.string.stats_downloaded, chapters.size.toString()),
            Triple(Icons.Rounded.Image, R.string.stats_pages, chapters.sumOf { it.pages }.toString()),
            Triple(Icons.Rounded.Done, R.string.stats_read, readUrls.size.toString()),
            Triple(Icons.Rounded.Storage, R.string.stats_storage, Formatter.formatShortFileSize(context, size)),
        )
    SettingsGroup(
        stringResource(R.string.section_statistics),
        rows.map { (icon, title, value) ->
            val row: @Composable () -> Unit = {
                SettingsRow(icon, stringResource(title)) {
                    Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            row
        },
    )
}

/** Back up and restore the Library and settings through a JSON file the user picks. */
@Composable
private fun BackupGroup(viewModel: MoreViewModel) {
    val messages = LocalAppMessages.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val backUp =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(LibraryBackup.MIME_TYPE)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                try {
                    viewModel.backUp(uri)
                    messages.show(resources.getString(R.string.backup_done))
                } catch (e: IOException) {
                    Log.w(TAG, "Backup failed", e)
                    messages.show(resources.getString(R.string.backup_failed, e.message.orEmpty()))
                }
            }
        }
    val restore =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                try {
                    val result = viewModel.restore(uri)
                    messages.show(resources.getString(R.string.restore_done, result.manga, result.chapters))
                } catch (e: IOException) {
                    Log.w(TAG, "Restore failed", e)
                    messages.show(resources.getString(R.string.restore_failed, e.message.orEmpty()))
                }
            }
        }
    SettingsGroup(
        stringResource(R.string.section_backup),
        listOf(
            {
                SettingsActionRow(
                    Icons.Rounded.Backup,
                    stringResource(R.string.backup_title),
                    onClick = { backUp.launch(LibraryBackup.fileName(System.currentTimeMillis())) },
                    summary = stringResource(R.string.backup_summary),
                )
            },
            {
                SettingsActionRow(
                    Icons.Rounded.Restore,
                    stringResource(R.string.restore_title),
                    onClick = { restore.launch(arrayOf(LibraryBackup.MIME_TYPE, "application/octet-stream")) },
                    summary = stringResource(R.string.restore_summary),
                )
            },
        ),
    )
}

@Composable
private fun EngineGroup(
    state: MoreState,
    viewModel: MoreViewModel,
    onSupportedSites: () -> Unit,
) {
    val engine = state.engine
    SettingsGroup(
        stringResource(R.string.section_engine),
        listOf(
            {
                Column {
                    SettingsRow(
                        Icons.Rounded.Memory,
                        if (engine ==
                            null
                        ) {
                            stringResource(R.string.engine_preparing)
                        } else {
                            stringResource(R.string.engine_version, engine.galleryDl, engine.python)
                        },
                        summary = stringResource(R.string.engine_update_summary),
                    )
                    Column(
                        Modifier.padding(start = Dimens.SettingsTextInset, end = Dimens.SettingsRowPadding, bottom = Dimens.SpaceL),
                        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                    ) {
                        state.engineError?.let { ErrorLine(stringResource(R.string.error_engine, it)) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                            FilledTonalButton(onClick = viewModel::updateEngine, enabled = engine != null && !state.updating) {
                                Text(stringResource(if (state.updating) R.string.engine_updating else R.string.engine_update))
                            }
                            if (engine?.hasUpdate ==
                                true
                            ) {
                                TextButton(onClick = viewModel::removeUpdate) { Text(stringResource(R.string.engine_remove_update)) }
                            }
                        }
                        when (val result = state.updateResult) {
                            is EngineUpdateResult.UpToDate -> Muted(stringResource(R.string.engine_up_to_date, result.version))
                            is EngineUpdateResult.Updated -> Muted(stringResource(R.string.engine_updated, result.version))
                            is EngineUpdateResult.Failed -> ErrorLine(stringResource(R.string.engine_update_failed, result.message))
                            null -> Unit
                        }
                    }
                }
            },
            {
                SettingsActionRow(
                    Icons.Rounded.Language,
                    stringResource(R.string.supported_sites),
                    onClick = onSupportedSites,
                    summary = stringResource(R.string.supported_sites_summary),
                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            },
        ),
    )
}

/** The app's source code: Apache-2.0, with the GPL-2.0 engine wrapper in `engine/`. */
private const val SOURCE_CODE_URL = "https://github.com/kouzen-neo/kazetsumi"

@Composable
private fun AboutGroup(
    state: MoreState,
    viewModel: MoreViewModel,
) {
    val context = LocalContext.current
    val saveToDownloads by appContainer()
        .settings.saveToDownloads.flow
        .collectAsStateWithLifecycle()
    SettingsGroup(
        stringResource(R.string.section_about),
        listOf(
            {
                Column {
                    SettingsRow(
                        Icons.Rounded.Info,
                        stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                        summary = stringResource(R.string.about_licences),
                    )
                    Column(
                        Modifier.padding(start = Dimens.SettingsTextInset, end = Dimens.SettingsRowPadding, bottom = Dimens.SpaceL),
                        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                            FilledTonalButton(onClick = viewModel::checkAppUpdate, enabled = !state.checkingAppUpdate) {
                                Text(
                                    stringResource(
                                        if (state.checkingAppUpdate) R.string.app_update_checking else R.string.app_update_check,
                                    ),
                                )
                            }
                            val available = state.appUpdateResult as? AppUpdateResult.Available
                            if (available != null) {
                                TextButton(
                                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, available.url.toUri())) },
                                ) { Text(stringResource(R.string.app_update_download)) }
                            }
                        }
                        when (val res = state.appUpdateResult) {
                            is AppUpdateResult.UpToDate -> Muted(stringResource(R.string.app_update_up_to_date, res.version))
                            is AppUpdateResult.Available -> Muted(stringResource(R.string.app_update_available, res.version))
                            is AppUpdateResult.Failed -> ErrorLine(stringResource(R.string.app_update_failed, res.message))
                            null -> Unit
                        }
                    }
                }
            },
            {
                SettingsRow(
                    Icons.Rounded.Code,
                    stringResource(R.string.about_source_code),
                    modifier =
                        Modifier.clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, SOURCE_CODE_URL.toUri()))
                        },
                    summary = SOURCE_CODE_URL,
                )
            },
            {
                SettingsRow(
                    Icons.Rounded.Folder,
                    stringResource(R.string.save_to_downloads_title),
                    summary = stringResource(R.string.about_folder, DownloadPaths.root(context, saveToDownloads).path),
                )
            },
        ),
    )
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: Int,
    summary: Int,
    setting: BooleanSetting,
) {
    val checked by setting.flow.collectAsStateWithLifecycle()
    SettingsSwitchRow(icon, stringResource(title), checked, setting::set, stringResource(summary))
}

/** Most choices shown as one row of segmented buttons. */
private const val SEGMENTED_MAX = 5

/** Short labels for chapter languages, as readers know them. */
private val LANGUAGE_LABELS = mapOf("en" to "EN", "ja" to "JP", "ko" to "KR", "zh" to "CN")

/** A row with a title and its choices; [options] are stored value to label. */
@Composable
private fun ChoiceRow(
    icon: ImageVector,
    title: Int,
    options: List<Pair<String, String>>,
    selected: String,
    setting: StringSetting,
    summary: Int? = null,
) {
    val haptic = LocalHapticFeedback.current
    Column {
        SettingsRow(icon, stringResource(title), summary = summary?.let { stringResource(it) })
        // A few choices fit one row of equal buttons; a long list (languages) wraps as chips.
        if (options.size <= SEGMENTED_MAX) {
            SegmentedChoice(
                options,
                selected,
                setting::set,
                Modifier.padding(start = Dimens.SettingsTextInset, end = Dimens.SettingsRowPadding, bottom = Dimens.SpaceL),
            )
            return@Column
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(start = Dimens.SettingsTextInset, end = Dimens.SettingsRowPadding, bottom = Dimens.SpaceL),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        ) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = selected == value,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        setting.set(value)
                    },
                    label = { Text(label) },
                )
            }
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}
