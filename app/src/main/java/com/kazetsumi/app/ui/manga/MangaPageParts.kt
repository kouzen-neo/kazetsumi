package com.kazetsumi.app.ui.manga

import android.text.format.Formatter
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.LibraryManga
import com.kazetsumi.app.library.MangaChapter
import com.kazetsumi.app.library.StorageUsage
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.errorText
import com.kazetsumi.app.ui.library.categoryLabel
import com.kazetsumi.app.ui.library.chapterThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sites without an installed source, shown with their usual spelling; others get a capital first letter. */
private val SITE_NAMES = mapOf("mangadex" to "MangaDex", "weebcentral" to "Weeb Central", "rawkuma" to "Rawkuma")

/** The chapters [view] keeps, in its order. */
internal fun List<MangaChapter>.shownIn(
    view: ChapterView,
    isRead: (String) -> Boolean,
): List<MangaChapter> =
    filterNot { (view.hideRead && isRead(it.url)) || (view.downloadedOnly && !it.isDownloaded) }
        .let { if (view.oldestFirst) it.reversed() else it }

/** Order and Hide read are settings shared by every manga; Downloaded only lasts while the page is open. */
@Composable
internal fun rememberChapterView(): Pair<ChapterView, (ChapterView) -> Unit> {
    val settings = appContainer().settings
    val oldestFirst by settings.oldestFirst.flow.collectAsStateWithLifecycle()
    val hideRead by settings.hideRead.flow.collectAsStateWithLifecycle()
    var downloadedOnly by rememberSaveable { mutableStateOf(false) }
    return ChapterView(oldestFirst, hideRead, downloadedOnly) to
        { view ->
            settings.oldestFirst.set(view.oldestFirst)
            settings.hideRead.set(view.hideRead)
            downloadedOnly = view.downloadedOnly
        }
}

/** "142 chapters · 12 downloaded, 340 MB" with the order and filter menu. */
@Composable
internal fun ChapterCount(
    total: Int,
    downloaded: List<LibraryChapter>,
    view: ChapterView,
    onViewChange: (ChapterView) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val size by produceState(0L, downloaded) { value = withContext(Dispatchers.IO) { StorageUsage.bytes(downloaded) } }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            listOf(
                pluralStringResource(R.plurals.chapter_count, total, total),
                if (downloaded.isEmpty()) "" else stringResource(R.string.downloaded_count, downloaded.size),
                if (size > 0) Formatter.formatShortFileSize(context, size) else "",
            ).filter { it.isNotEmpty() }.joinToString(" · "),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        ChapterViewMenu(view, onViewChange)
    }
}

@Composable
internal fun mangaInfo(
    state: MangaState,
    saved: LibraryManga?,
): MangaInfo {
    val context = LocalContext.current
    val details = state.details
    val site = state.ref?.site.orEmpty()
    val siteName = appContainer().source(site)?.name ?: SITE_NAMES[site.lowercase()] ?: site.replaceFirstChar { it.uppercase() }
    val coverUrl = saved?.coverUrl ?: state.ref?.coverUrl
    val firstPage by produceState<Any?>(null, coverUrl, saved?.chapters) {
        val first = saved?.chapters?.firstOrNull()
        if (coverUrl == null && first != null) value = withContext(Dispatchers.IO) { chapterThumbnail(context, first) }
    }
    val facts =
        listOf(
            siteName,
            if (state.fromPublisher) stringResource(R.string.from_publisher) else "",
            details?.status?.replaceFirstChar { it.uppercase() }.orEmpty(),
            details?.year?.toString().orEmpty(),
            saved
                ?.category
                ?.takeIf { it.isNotEmpty() }
                ?.let { categoryLabel(it) }
                .orEmpty(),
        ).filter { it.isNotEmpty() }
    return MangaInfo(
        title = state.ref?.title.orEmpty(),
        cover = coverUrl ?: firstPage,
        authors = details?.authors.orEmpty().joinToString(),
        facts = facts.joinToString(" · "),
        description = details?.description.orEmpty(),
        tags = details?.tags.orEmpty(),
    )
}

@Composable
internal fun mangaErrorText(error: MangaError): String =
    when (error) {
        is MangaError.Source -> stringResource(R.string.error_source, error.name, error.message)
        is MangaError.Link -> errorText(error.failure)
    }
