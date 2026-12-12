package com.kazetsumi.app.ui.components

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Formats chapter release and download timestamps for list rows. */
object ChapterDate {
    /** Returns a short localised date for [epochMillis], or an empty string when unknown (<= 0). */
    fun format(
        epochMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        if (epochMillis <= 0L) return ""
        val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)
    }
}
