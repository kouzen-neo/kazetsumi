package com.kazetsumi.app.ui.more

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.kazetsumi.app.BuildConfig
import com.kazetsumi.app.R
import com.kazetsumi.app.engine.AppUpdateResult
import com.kazetsumi.app.engine.EngineUpdateResult
import com.kazetsumi.app.ui.components.SettingsGroup
import com.kazetsumi.app.ui.components.SettingsRow
import com.kazetsumi.app.ui.theme.Dimens

@Composable
internal fun EngineSection(
    state: MoreState,
    viewModel: MoreViewModel,
) {
    val engine = state.engine
    SettingsGroup(
        null,
        listOf(
            {
                Column {
                    SettingsRow(
                        Icons.Rounded.Memory,
                        if (engine == null) {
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
                            if (engine?.hasUpdate == true) {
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
        ),
    )
}

/** The app's source code: Apache-2.0, with the GPL-2.0 engine wrapper in `engine/`. */
private const val SOURCE_CODE_URL = "https://github.com/kouzen-neo/kazetsumi"

@Composable
internal fun AboutSection(
    state: MoreState,
    viewModel: MoreViewModel,
) {
    val context = LocalContext.current
    SettingsGroup(
        null,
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
        ),
    )
}
