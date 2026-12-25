package com.kazetsumi.app.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.settings.BooleanSetting
import com.kazetsumi.app.settings.StringSetting
import com.kazetsumi.app.ui.components.SegmentedChoice
import com.kazetsumi.app.ui.components.SettingsRow
import com.kazetsumi.app.ui.components.SettingsSwitchRow
import com.kazetsumi.app.ui.theme.Dimens

@Composable
internal fun SwitchRow(
    icon: ImageVector,
    title: Int,
    summary: Int,
    setting: BooleanSetting,
    onChanged: (Boolean) -> Unit = {},
) {
    val checked by setting.flow.collectAsStateWithLifecycle()
    SettingsSwitchRow(
        icon,
        stringResource(title),
        checked,
        onCheckedChange = {
            setting.set(it)
            onChanged(it)
        },
        summary = stringResource(summary),
    )
}

/** Most choices shown as one row of segmented buttons. */
private const val SEGMENTED_MAX = 5

/** A row with a title and its choices; [options] are stored value to label. */
@Composable
internal fun ChoiceRow(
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
                Modifier.padding(start = Dimens.SettingsRowPadding, end = Dimens.SettingsRowPadding, bottom = Dimens.SpaceL),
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
internal fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun ErrorLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}
