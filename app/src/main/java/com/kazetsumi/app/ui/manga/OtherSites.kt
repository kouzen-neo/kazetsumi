package com.kazetsumi.app.ui.manga

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.theme.Dimens

/** Lets the user pick which gallery-dl-supported site to search for [title]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtherSitePicker(
    title: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val pack by appContainer().packs.pack.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.search_other_sites_for, title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = Dimens.ScreenMargin, vertical = Dimens.SpaceS),
        )
        LazyColumn(contentPadding = PaddingValues(bottom = Dimens.SpaceXl)) {
            items(pack?.searchSites.orEmpty(), key = { it.host }) { site ->
                ListItem(
                    headlineContent = { Text(site.name) },
                    supportingContent = { Text(site.host) },
                    leadingContent = { Icon(Icons.Rounded.Public, contentDescription = null) },
                    modifier = Modifier.clickable { onPick(site.searchUrl(title)) },
                )
            }
        }
    }
}

/** Says why chapters are missing here and offers the other-site search. */
@Composable
fun MissingChaptersNote(
    note: String,
    onSearchOtherSites: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onSearchOtherSites != null) {
            FilledTonalButton(onClick = onSearchOtherSites) {
                Icon(Icons.Rounded.TravelExplore, contentDescription = null)
                Spacer(Modifier.width(Dimens.SpaceS))
                Text(stringResource(R.string.search_other_sites))
            }
        }
    }
}

/** The note for a loaded list with missing chapters or none at all; null when it looks complete. */
@Composable
fun missingChaptersText(state: MangaState): String? {
    if (!state.loaded || state.sourceId.isEmpty()) return null
    if (state.online.isEmpty()) {
        return stringResource(
            when {
                state.publisher == PublisherSupport.CHECKING -> R.string.publisher_checking
                state.external.isNotEmpty() -> R.string.no_chapters_licensed
                else -> R.string.no_chapters
            },
        )
    }
    if (state.fromPublisher) return null
    val lastChapter = state.details?.lastChapter.orEmpty()
    val last = lastChapter.toBigDecimalOrNull()
    val newest = state.online.mapNotNull { it.number.toBigDecimalOrNull() }.maxOrNull()
    return when {
        last != null && (newest == null || newest < last) ->
            stringResource(R.string.chapters_incomplete, newest?.toPlainString() ?: "0", lastChapter)
        state.external.isNotEmpty() -> stringResource(R.string.chapters_partly_licensed)
        else -> null
    }
}
