package com.kazetsumi.app.ui.manga

import android.content.res.Resources
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.LibraryManga
import com.kazetsumi.app.library.MangaRef
import com.kazetsumi.app.share.ShareActions
import com.kazetsumi.app.ui.components.AppMessages
import com.kazetsumi.app.ui.components.LocalAppMessages
import com.kazetsumi.app.ui.components.appContainer
import kotlinx.coroutines.launch
import java.io.IOException

/** Library changes from the manga page, with their messages. They finish even when the page closes. */
class MangaActions(
    private val container: AppContainer,
    private val messages: AppMessages,
    private val resources: Resources,
    private val haptic: HapticFeedback,
) {
    private val library = container.library

    private fun launch(block: suspend () -> Unit) {
        container.appScope.launch { block() }
    }

    fun toggleBookmark(
        ref: MangaRef,
        sourceId: String,
    ) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        launch {
            val saved = library.toggleBookmark(ref, sourceId)
            messages.show(resources.getString(if (saved) R.string.bookmark_added else R.string.bookmark_removed))
        }
    }

    fun toggleRead(
        chapterUrl: String,
        mangaKey: String,
    ) = launch { library.toggleChapterRead(chapterUrl, mangaKey) }

    fun markRead(
        chapterUrls: List<String>,
        mangaKey: String,
    ) = launch {
        library.markChaptersRead(mangaKey, chapterUrls)
        messages.show(resources.getQuantityString(R.plurals.chapters_marked_read, chapterUrls.size, chapterUrls.size))
    }

    fun setCategory(
        mangaKey: String,
        category: String,
    ) = launch { library.setCategory(mangaKey, category) }

    fun sendPages(
        chapter: LibraryChapter,
        manga: MangaRef,
    ) = launch {
        try {
            ShareActions.sendPages(container.context, chapter, manga.title, manga.coverUrl)
        } catch (e: IOException) {
            Log.w(TAG, "Sending pages failed", e)
            messages.show(resources.getString(R.string.share_failed, e.message.orEmpty()))
        }
    }

    fun delete(
        chapters: List<LibraryChapter>,
        mangaKey: String,
    ) {
        if (chapters.isEmpty()) return
        val urls = chapters.map { it.url }.toSet()
        removeWithUndo(
            chapters.singleOrNull()?.let { resources.getString(R.string.chapter_deleted, it.label) }
                ?: resources.getQuantityString(R.plurals.chapters_deleted, chapters.size, chapters.size),
            remove = { library.removeChapters(mangaKey, urls) },
            chapters = { before -> before.chapters.filter { it.url in urls } },
        )
    }

    fun deleteManga(manga: LibraryManga) =
        removeWithUndo(
            resources.getString(R.string.manga_deleted, manga.title),
            remove = { library.removeManga(manga.key) },
            chapters = { it.chapters },
        )

    /** Removal is immediate in the list; the files go only once the Undo message has passed. */
    private fun removeWithUndo(
        text: String,
        remove: suspend () -> LibraryManga?,
        chapters: (LibraryManga) -> List<LibraryChapter>,
    ) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        launch {
            val before = remove() ?: return@launch
            messages.showUndo(
                text,
                resources.getString(R.string.undo),
                onUndo = { library.restore(before) },
                onFinal = { library.purgeChapters(chapters(before)) },
            )
        }
    }

    private companion object {
        const val TAG = "MangaActions"
    }
}

@Composable
fun rememberMangaActions(): MangaActions {
    val container = appContainer()
    val messages = LocalAppMessages.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    return remember(container, messages, resources, haptic) { MangaActions(container, messages, resources, haptic) }
}
