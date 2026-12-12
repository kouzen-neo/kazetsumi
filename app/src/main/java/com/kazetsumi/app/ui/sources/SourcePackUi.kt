package com.kazetsumi.app.ui.sources

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.browse.REPORT_BROKEN_SOURCE_URL
import com.kazetsumi.app.ui.components.SettingsGroup
import com.kazetsumi.app.ui.components.SettingsRow
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.components.appViewModel
import com.kazetsumi.app.ui.theme.Dimens

/** MIME types a .kzs pick may arrive as; file managers rarely know the extension. */
private val PACK_TYPES = arrayOf("application/octet-stream", "application/zip", "*/*")

/** What Browse shows while no source pack is installed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SourcePackEmpty(modifier: Modifier = Modifier) {
    val viewModel = appViewModel { SourcePackViewModel(it) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::installFile) }
    Column(
        modifier.fillMaxSize().padding(Dimens.SpaceXl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM, Alignment.CenterVertically),
    ) {
        Icon(Icons.Rounded.Extension, null, Modifier.size(Dimens.LoadingIndicatorSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.sources_none_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.sources_none_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (state.busy) {
            LoadingIndicator()
        } else {
            Button(onClick = viewModel::installOrUpdate) { Text(stringResource(R.string.sources_install)) }
            TextButton(onClick = { pickFile.launch(PACK_TYPES) }) { Text(stringResource(R.string.sources_install_file)) }
        }
        state.error?.let { ErrorText(it) }
    }
}

/** The Sources block on More: version, update, install from a file, remove. */
@Composable
fun SourcesGroup() {
    val viewModel = appViewModel { SourcePackViewModel(it) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pack by appContainer().packs.pack.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::installFile) }
    val current = pack
    val title =
        when {
            current == null -> stringResource(R.string.sources_not_installed)
            current.builtIn -> stringResource(R.string.sources_built_in)
            else -> stringResource(R.string.sources_version, current.version)
        }
    val summary =
        current?.sources?.joinToString(", ") { it.name }
            ?: stringResource(R.string.sources_none_body)
    SettingsGroup(
        stringResource(R.string.section_sources),
        listOf {
            Column {
                SettingsRow(Icons.Rounded.Extension, title, summary = summary) {
                    // Remove sits beside the title; three buttons in one row do not fit a phone.
                    if (current != null && !current.builtIn) {
                        IconButton(onClick = viewModel::remove, enabled = !state.busy) {
                            Icon(Icons.Rounded.Delete, stringResource(R.string.sources_remove))
                        }
                    }
                }
                Column(
                    Modifier.padding(start = Dimens.SettingsTextInset, end = Dimens.SettingsRowPadding, bottom = Dimens.SpaceL),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                        FilledTonalButton(onClick = viewModel::installOrUpdate, enabled = !state.busy && current?.builtIn != true) {
                            Text(
                                stringResource(
                                    when {
                                        state.busy -> R.string.sources_working
                                        current == null -> R.string.sources_install
                                        else -> R.string.sources_update
                                    },
                                ),
                            )
                        }
                        TextButton(onClick = { pickFile.launch(PACK_TYPES) }, enabled = !state.busy) {
                            Text(stringResource(R.string.sources_from_file))
                        }
                    }
                    TextButton(
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, REPORT_BROKEN_SOURCE_URL.toUri())) },
                    ) { Text(stringResource(R.string.report_broken_source)) }
                    if (state.upToDate) {
                        Text(
                            stringResource(R.string.sources_up_to_date),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.error?.let { ErrorText(it) }
                }
            }
        },
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
}
