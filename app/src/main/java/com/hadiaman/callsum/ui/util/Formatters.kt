package com.hadiaman.callsum.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object Formatters {

    /** 252_000 → "4:12", 3_723_000 → "1:02:03". */
    fun duration(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(Locale.ROOT, h, m, s) else "%d:%02d".format(Locale.ROOT, m, s)
    }

    /** Transcript offsets "mm:ss" or "h:mm:ss" → millis; null if malformed. */
    fun parseTimestamp(timestamp: String?): Long? {
        val parts = timestamp?.trim()?.split(':')?.map { it.toIntOrNull() } ?: return null
        if (parts.size !in 2..3 || parts.any { it == null || it < 0 }) return null
        val seconds = parts.fold(0L) { acc, part -> acc * 60 + part!! }
        return seconds * 1000
    }

    fun time(epochMs: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
            .format(Instant.ofEpochMilli(epochMs).atZone(zone))

    fun dateTime(epochMs: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
            .format(Instant.ofEpochMilli(epochMs).atZone(zone))

    fun localDate(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()

    /** "Today", "Yesterday", "Monday, 24 Nov", or "24 Nov 2025" for other years. */
    fun dayLabel(
        date: LocalDate,
        today: LocalDate,
        todayLabel: String,
        yesterdayLabel: String,
        locale: Locale = Locale.getDefault(),
    ): String = when {
        date == today -> todayLabel
        date == today.minusDays(1) -> yesterdayLabel
        date.year == today.year -> DateTimeFormatter.ofPattern("EEEE, d MMM", locale).format(date)
        else -> DateTimeFormatter.ofPattern("d MMM yyyy", locale).format(date)
    }
}
