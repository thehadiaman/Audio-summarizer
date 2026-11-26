package com.hadiaman.callsum.ui

import com.google.common.truth.Truth.assertThat
import com.hadiaman.callsum.domain.model.ActionItem
import com.hadiaman.callsum.domain.model.CallSummary
import com.hadiaman.callsum.domain.model.Sentiment
import com.hadiaman.callsum.domain.model.TranscriptLine
import com.hadiaman.callsum.ui.detail.activeLineIndex
import androidx.compose.ui.text.style.TextDirection
import com.hadiaman.callsum.ui.util.Formatters
import com.hadiaman.callsum.ui.util.dominantTextDirection
import com.hadiaman.callsum.ui.util.toShareText
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class FormattersTest {

    @Test
    fun `durations format as m-ss or h-mm-ss`() {
        assertThat(Formatters.duration(252_000)).isEqualTo("4:12")
        assertThat(Formatters.duration(3_723_000)).isEqualTo("1:02:03")
        assertThat(Formatters.duration(-5)).isEqualTo("0:00")
    }

    @Test
    fun `transcript timestamps parse to millis`() {
        assertThat(Formatters.parseTimestamp("00:42")).isEqualTo(42_000)
        assertThat(Formatters.parseTimestamp("1:02:03")).isEqualTo(3_723_000)
        assertThat(Formatters.parseTimestamp("abc")).isNull()
        assertThat(Formatters.parseTimestamp("12")).isNull()
        assertThat(Formatters.parseTimestamp(null)).isNull()
    }

    @Test
    fun `day labels`() {
        val today = LocalDate.of(2026, 11, 26)
        fun label(date: LocalDate) = Formatters.dayLabel(date, today, "Today", "Yesterday", Locale.UK)

        assertThat(label(today)).isEqualTo("Today")
        assertThat(label(today.minusDays(1))).isEqualTo("Yesterday")
        assertThat(label(LocalDate.of(2026, 11, 23))).isEqualTo("Monday, 23 Nov")
        assertThat(label(LocalDate.of(2025, 3, 1))).isEqualTo("1 Mar 2025")
    }

    @Test
    fun `text direction follows the dominant script`() {
        assertThat(dominantTextDirection("السلام عليكم، معك عمر من مركز الصيانة.")).isEqualTo(TextDirection.Rtl)
        assertThat(dominantTextDirection("وعليكم السلام. I want to book the 60,000 km service.")).isEqualTo(TextDirection.Ltr)
        assertThat(dominantTextDirection("ഹലോ മോനേ, സുഖമാണോ?")).isEqualTo(TextDirection.Ltr)
        assertThat(dominantTextDirection("12:30")).isEqualTo(TextDirection.Ltr)
    }

    @Test
    fun `active transcript line follows playback position`() {
        val lines = listOf(
            TranscriptLine("A", "hi", "00:00"),
            TranscriptLine("B", "hello", "00:05"),
            TranscriptLine("A", "no timestamp", null),
            TranscriptLine("B", "bye", "00:30"),
        )
        assertThat(activeLineIndex(lines, 0)).isEqualTo(0)
        assertThat(activeLineIndex(lines, 12_000)).isEqualTo(1)
        assertThat(activeLineIndex(lines, 31_000)).isEqualTo(3)
    }

    @Test
    fun `share text lists key points and action items`() {
        val summary = CallSummary(
            title = "Car service booking",
            overview = "Booked for Saturday.",
            keyPoints = listOf("Costs 450 AED"),
            actionItems = listOf(ActionItem("Bring the car", owner = "Hadi", due = "Saturday"), ActionItem("Pay")),
            participants = emptyList(),
            spokenLanguages = listOf("Arabic"),
            sentiment = Sentiment.POSITIVE,
            transcript = emptyList(),
            model = "gemini-3.8-flash",
            summaryLanguage = "English",
            createdAt = 0,
        )

        assertThat(summary.toShareText("Key points", "Action items", "Summarised with CallSum")).isEqualTo(
            """
            Car service booking

            Booked for Saturday.

            Key points
            • Costs 450 AED

            Action items
            ☐ Bring the car (Hadi, Saturday)
            ☐ Pay

            — Summarised with CallSum
            """.trimIndent(),
        )
    }
}
