package com.kazetsumi.app.ui.reader

import com.kazetsumi.app.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderModesTest {
    @Test
    fun savedMangaModeWins() {
        assertEquals(Settings.READER_PAGED_LTR, ReaderModes.resolve(Settings.READER_PAGED_LTR, "ja", Settings.READER_WEBTOON))
    }

    @Test
    fun languageDecidesWhenNothingIsSaved() {
        assertEquals(Settings.READER_PAGED_RTL, ReaderModes.resolve("", "ja", Settings.READER_WEBTOON))
        assertEquals(Settings.READER_WEBTOON, ReaderModes.resolve("", "ko", Settings.READER_PAGED_LTR))
        assertEquals(Settings.READER_WEBTOON, ReaderModes.resolve("", "zh-hk", Settings.READER_PAGED_LTR))
    }

    @Test
    fun otherLanguagesAndUnknownModesUseTheGlobalSetting() {
        assertEquals(Settings.READER_PAGED_LTR, ReaderModes.resolve("", "en", Settings.READER_PAGED_LTR))
        assertEquals(Settings.READER_PAGED_LTR, ReaderModes.resolve("OLD", "", Settings.READER_PAGED_LTR))
    }
}
