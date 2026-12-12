package com.kazetsumi.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class ChapterDateTest {
    @Test
    fun formatsKnownTimestampAndReturnsEmptyForUnknown() {
        assertEquals("", ChapterDate.format(0L))
        assertEquals("", ChapterDate.format(-1L))
        val millis = Instant.parse("2026-12-11T09:53:00Z").toEpochMilli()
        val formatted = ChapterDate.format(millis, ZoneOffset.UTC, Locale.US)
        assertTrue("Expected date containing 2026, got '$formatted'", formatted.contains("2026"))
        assertTrue("Expected date containing 11, got '$formatted'", formatted.contains("11"))
    }
}
