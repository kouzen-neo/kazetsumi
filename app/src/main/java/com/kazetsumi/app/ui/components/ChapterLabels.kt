package com.kazetsumi.app.ui.components

import android.content.Context
import com.kazetsumi.app.R

/** "Vol. 3 · Chapter 12: Title" from the parts a site provides. */
fun chapterLabeler(context: Context): (volume: String, number: String, title: String) -> String {
    val chapterTemplate = context.getString(R.string.chapter_label)
    val volumeTemplate = context.getString(R.string.volume_label)
    return { volume, number, title -> chapterLabel(volumeTemplate, chapterTemplate, volume, number, title) }
}

private fun chapterLabel(
    volumeTemplate: String,
    chapterTemplate: String,
    volume: String,
    number: String,
    title: String,
): String {
    val head =
        listOfNotNull(
            volume.takeIf { it.isNotEmpty() }?.let { volumeTemplate.format(it) },
            number.takeIf { it.isNotEmpty() }?.let { chapterTemplate.format(it) },
        ).joinToString(" · ")
    return listOf(head, title).filter { it.isNotEmpty() }.joinToString(": ")
}
