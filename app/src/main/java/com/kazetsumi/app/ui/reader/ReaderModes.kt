package com.kazetsumi.app.ui.reader

import com.kazetsumi.app.settings.Settings

/** Picks the reading mode for a chapter. */
object ReaderModes {
    private val VALID = setOf(Settings.READER_WEBTOON, Settings.READER_PAGED_RTL, Settings.READER_PAGED_LTR)

    /** Default by chapter language: Japanese manga read right to left, Korean and Chinese comics are webtoons. */
    private val BY_LANGUAGE =
        mapOf(
            "ja" to Settings.READER_PAGED_RTL,
            "ko" to Settings.READER_WEBTOON,
            "zh" to Settings.READER_WEBTOON,
        )

    /** The manga's saved mode, else the default for its language, else the global setting. */
    fun resolve(
        mangaMode: String,
        language: String,
        globalMode: String,
    ): String =
        mangaMode.takeIf { it in VALID }
            ?: BY_LANGUAGE[language.substringBefore('-').lowercase()]
            ?: globalMode
}
