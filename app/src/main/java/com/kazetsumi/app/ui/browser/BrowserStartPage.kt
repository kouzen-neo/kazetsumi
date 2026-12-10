package com.kazetsumi.app.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.theme.Corners
import com.kazetsumi.app.ui.theme.Dimens
import com.kazetsumi.source.api.SiteLink

private const val START_COLUMNS = 3

/** What an empty tab shows: popular manga sites and the way to every supported site. */
@Composable
fun BrowserStartPage(
    /** From the source pack; empty when none is installed. */
    startSites: List<SiteLink>,
    siteCount: Int,
    onOpen: (String) -> Unit,
    onAllSites: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        if (startSites.isNotEmpty()) {
            Text(stringResource(R.string.browser_popular_sites), style = MaterialTheme.typography.titleMedium)
        }
        startSites.chunked(START_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
                row.forEach { site -> SiteTile(site, { onOpen(site.url) }, Modifier.weight(1f)) }
                repeat(START_COLUMNS - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Corners.Card))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(onClick = onAllSites)
                .padding(Dimens.SpaceL),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
        ) {
            Icon(Icons.Rounded.Language, null)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.supported_sites), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (siteCount >
                        0
                    ) {
                        pluralStringResource(R.plurals.browser_all_sites_count, siteCount, siteCount)
                    } else {
                        stringResource(R.string.supported_sites_summary)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            stringResource(R.string.browser_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SiteTile(
    site: SiteLink,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(Corners.Card))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(vertical = Dimens.SpaceL, horizontal = Dimens.SpaceS),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
    ) {
        Box(
            Modifier
                .size(
                    Dimens.SiteInitial,
                ).clip(RoundedCornerShape(Corners.Field))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(site.name.take(1), style = MaterialTheme.typography.titleMedium)
        }
        Text(
            site.name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
