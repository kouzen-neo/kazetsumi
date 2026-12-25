package com.kazetsumi.app.share

import android.content.Context
import com.kazetsumi.app.library.CbzPages
import com.kazetsumi.app.library.ChapterFiles
import com.kazetsumi.app.library.LibraryChapter
import com.kazetsumi.app.library.PdfPages
import java.io.File

/** Page images of a downloaded chapter, whatever format it was saved in. */
object ChapterPages {
    suspend fun files(
        context: Context,
        chapter: LibraryChapter,
    ): List<File> =
        when {
            chapter.isPdf -> PdfPages.extractPages(context, chapter.pdfPath)
            chapter.isCbz -> CbzPages.extractPages(context, chapter.cbzPath)
            else -> ChapterFiles.pages(chapter.directory)
        }
}
