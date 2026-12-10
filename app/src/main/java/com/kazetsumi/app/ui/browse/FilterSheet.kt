package com.kazetsumi.app.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.components.ErrorBlock
import com.kazetsumi.app.ui.theme.Dimens
import com.kazetsumi.source.api.SeriesStatus
import com.kazetsumi.source.api.SourceFilters

private val STATUS_LABELS =
    listOf(
        SeriesStatus.ONGOING to R.string.status_ongoing,
        SeriesStatus.COMPLETED to R.string.status_completed,
        SeriesStatus.HIATUS to R.string.status_hiatus,
        SeriesStatus.CANCELLED to R.string.status_cancelled,
    )

/**
 * Status and genres for Browse. Choices are kept in the sheet until Apply, so the grid reloads
 * once, not on every tap.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilterSheet(
    options: SourceFilters?,
    error: String?,
    genres: Set<String>,
    status: SeriesStatus?,
    onRetry: () -> Unit,
    onApply: (Set<String>, SeriesStatus?) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var pickedGenres by remember { mutableStateOf(genres) }
    var pickedStatus by remember { mutableStateOf(status) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenMargin)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        ) {
            Text(stringResource(R.string.filter_status), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                STATUS_LABELS.forEach { (value, label) ->
                    FilterChip(
                        selected = pickedStatus == value,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            pickedStatus = if (pickedStatus == value) null else value
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Text(stringResource(R.string.filter_genres), style = MaterialTheme.typography.titleMedium)
            when {
                options != null ->
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                        options.genres.forEach { genre ->
                            FilterChip(
                                selected = genre.id in pickedGenres,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    pickedGenres = if (genre.id in pickedGenres) pickedGenres - genre.id else pickedGenres + genre.id
                                },
                                label = { Text(genre.name) },
                            )
                        }
                    }
                error != null -> ErrorBlock(stringResource(R.string.filter_error, error), onRetry)
                else ->
                    Box(Modifier.fillMaxWidth().padding(Dimens.SpaceL), contentAlignment = Alignment.Center) {
                        LoadingIndicator(Modifier.size(Dimens.LoadingIndicatorSize))
                    }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = Dimens.SpaceM),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS, Alignment.End),
            ) {
                TextButton(onClick = {
                    pickedGenres = emptySet()
                    pickedStatus = null
                }) { Text(stringResource(R.string.filter_reset)) }
                Button(onClick = { onApply(pickedGenres, pickedStatus) }) { Text(stringResource(R.string.filter_apply)) }
            }
        }
    }
}
