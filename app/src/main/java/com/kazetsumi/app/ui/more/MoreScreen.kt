package com.kazetsumi.app.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.components.ScreenHeader
import com.kazetsumi.app.ui.components.SettingsActionRow
import com.kazetsumi.app.ui.components.SettingsGroup
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.components.screenContentPadding
import com.kazetsumi.app.ui.theme.Dimens
import com.kazetsumi.app.ui.theme.Palette

/** Pages behind the More tab, in the order it lists them. */
enum class MoreSection(
    val icon: ImageVector,
    val title: Int,
    val summary: Int,
) {
    APPEARANCE(Icons.Rounded.Palette, R.string.section_appearance, R.string.section_appearance_summary),
    LIBRARY(Icons.Rounded.CollectionsBookmark, R.string.section_library, R.string.section_library_summary),
    DOWNLOADS(Icons.Rounded.Download, R.string.section_downloads, R.string.section_downloads_summary),
    BROWSE(Icons.Rounded.Explore, R.string.section_browse, R.string.section_browse_summary),
    NETWORK(Icons.Rounded.Public, R.string.section_network, R.string.section_network_summary),
    BACKUP(Icons.Rounded.Backup, R.string.section_backup, R.string.section_backup_summary),
    STATISTICS(Icons.Rounded.BarChart, R.string.section_statistics, R.string.section_statistics_summary),
    ENGINE(Icons.Rounded.Memory, R.string.section_engine, R.string.section_engine_summary),
    ABOUT(Icons.Rounded.Info, R.string.section_about, R.string.section_about_summary),
}

private val SETTINGS_SECTIONS =
    listOf(MoreSection.APPEARANCE, MoreSection.LIBRARY, MoreSection.DOWNLOADS, MoreSection.BROWSE, MoreSection.NETWORK, MoreSection.BACKUP)
private val APP_SECTIONS = listOf(MoreSection.STATISTICS, MoreSection.ENGINE, MoreSection.ABOUT)

/** A short list of pages: updates and sites, settings by topic, and the app itself. */
@Composable
fun MoreScreen(
    onUpdates: () -> Unit,
    onSupportedSites: () -> Unit,
    onSection: (MoreSection) -> Unit,
) {
    Scaffold(topBar = { ScreenHeader(title = stringResource(R.string.tab_more)) }) { padding ->
        LazyColumn(
            contentPadding = screenContentPadding(padding, bottom = Dimens.NavBarClearance, extraTop = Dimens.SpaceS),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            item {
                SettingsGroup(
                    null,
                    listOf(
                        { PageRow(Icons.Rounded.NewReleases, R.string.updates_title, R.string.updates_summary, onUpdates) },
                        { PageRow(Icons.Rounded.Language, R.string.supported_sites, R.string.supported_sites_summary, onSupportedSites) },
                    ),
                )
            }
            item { SectionGroup(SETTINGS_SECTIONS, onSection) }
            item { SectionGroup(APP_SECTIONS, onSection) }
        }
    }
}

@Composable
private fun SectionGroup(
    sections: List<MoreSection>,
    onSection: (MoreSection) -> Unit,
) = SettingsGroup(
    null,
    sections.map { section -> { PageRow(section.icon, section.title, section.summary, onClick = { onSection(section) }) } },
)

@Composable
private fun PageRow(
    icon: ImageVector,
    title: Int,
    summary: Int,
    onClick: () -> Unit,
) = SettingsActionRow(icon, stringResource(title), onClick, summary = stringResource(summary)) {
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One page of settings or app info. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreSectionScreen(
    section: MoreSection,
    onBack: () -> Unit,
) {
    val viewModel = appViewModel { MoreViewModel(it) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(section.title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    screenContentPadding(padding, bottom = padding.calculateBottomPadding() + Dimens.SpaceXl, extraTop = Dimens.SpaceS),
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            when (section) {
                MoreSection.APPEARANCE -> AppearanceSection()
                MoreSection.LIBRARY -> LibrarySection()
                MoreSection.DOWNLOADS -> DownloadsSection()
                MoreSection.BROWSE -> BrowseSection()
                MoreSection.NETWORK -> NetworkSection(viewModel)
                MoreSection.BACKUP -> BackupSection(viewModel)
                MoreSection.STATISTICS -> StatisticsSection()
                MoreSection.ENGINE -> EngineSection(state, viewModel)
                MoreSection.ABOUT -> AboutSection(state, viewModel)
            }
        }
    }
}
