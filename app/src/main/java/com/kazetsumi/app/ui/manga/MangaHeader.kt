package com.kazetsumi.app.ui.manga

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextOverflow
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.components.Cover
import com.kazetsumi.app.ui.theme.Dimens

private const val COLLAPSED_DESCRIPTION_LINES = 3

/** Long titles are cut here so the cover and button stay in view. */
private const val TITLE_MAX_LINES = 4

/** What the header shows about a manga; blank parts are left out. */
data class MangaInfo(
    val title: String,
    val cover: Any?,
    val authors: String = "",
    /** Site, status, year, and category in one line. */
    val facts: String = "",
    val description: String = "",
    val tags: List<String> = emptyList(),
)

/** Label for the main button: [chapter] is empty until its name is known. */
data class ReadButton(
    val started: Boolean,
    val chapter: String,
)

/** Cover, title, facts, one main button, and a folded description. */
@Composable
fun MangaHeader(
    info: MangaInfo,
    readButton: ReadButton?,
    onRead: () -> Unit,
    /** Null when the chapter list loads by itself. */
    onCheckNew: (() -> Unit)?,
    checking: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceL)) {
            Cover(info.cover, Modifier.width(Dimens.DetailCoverWidth))
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Text(
                    info.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = TITLE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                if (info.authors.isNotEmpty()) {
                    Text(
                        stringResource(R.string.by_authors, info.authors),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(info.facts, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (readButton != null) {
            Button(onClick = onRead, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(Dimens.IconS))
                Spacer(Modifier.width(Dimens.SpaceS))
                val action = stringResource(if (readButton.started) R.string.continue_reading else R.string.start_reading)
                Text(
                    listOf(action, readButton.chapter).filter { it.isNotEmpty() }.joinToString(" · "),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onCheckNew != null) {
            OutlinedButton(onClick = onCheckNew, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (checking) R.string.checking_chapters else R.string.check_new_chapters))
            }
        }
        if (info.description.isNotEmpty() || info.tags.isNotEmpty()) About(info)
    }
}

/** Description and tags; three lines until tapped. */
@Composable
private fun About(info: MangaInfo) {
    var expanded by remember { mutableStateOf(false) }
    val linkColor = MaterialTheme.colorScheme.primary
    val description = remember(info.description, linkColor) { MangaDexMarkdown.render(info.description, SpanStyle(color = linkColor)) }
    val toggleLabel = stringResource(if (expanded) R.string.show_less else R.string.show_more)
    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = toggleLabel) { expanded = !expanded }.animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
    ) {
        if (description.isNotEmpty()) {
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_DESCRIPTION_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (info.tags.isNotEmpty() && (expanded || description.isEmpty())) {
            Text(info.tags.joinToString(" · "), style = MaterialTheme.typography.labelMedium)
        }
        Text(toggleLabel, style = MaterialTheme.typography.labelLarge, color = linkColor)
    }
}
