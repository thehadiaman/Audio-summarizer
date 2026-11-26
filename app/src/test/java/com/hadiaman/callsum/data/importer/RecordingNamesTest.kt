package com.hadiaman.callsum.data.importer

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class RecordingNamesTest {
    private val dubai = ZoneId.of("Asia/Dubai")

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0) =
        LocalDateTime.of(y, mo, d, h, mi, s).atZone(dubai).toInstant().toEpochMilli()

    @Test
    fun `samsung call recorder names`() {
        assertThat(RecordingNames.parse("Call recording Ahmed Ali_241126_093012.m4a", dubai))
            .isEqualTo(RecordingNames.Parsed("Ahmed Ali", at(2024, 11, 26, 9, 30, 12)))
        assertThat(RecordingNames.parse("+971501234567_250102_184500.m4a", dubai))
            .isEqualTo(RecordingNames.Parsed("+971501234567", at(2025, 1, 2, 18, 45)))
    }

    @Test
    fun `xiaomi call recorder names`() {
        assertThat(RecordingNames.parse("Ahmed(+971501234567)_20241126093012.mp3", dubai))
            .isEqualTo(RecordingNames.Parsed("Ahmed", at(2024, 11, 26, 9, 30, 12)))
        assertThat(RecordingNames.parse("(+971 50 123 4567)_20241126093012.mp3", dubai).title)
            .isEqualTo("+971 50 123 4567")
    }

    @Test
    fun `generic date stamps anywhere in the name`() {
        assertThat(RecordingNames.parse("Call with Mom 2025-03-01 18-45.wav", dubai))
            .isEqualTo(RecordingNames.Parsed("Call with Mom", at(2025, 3, 1, 18, 45)))
    }

    @Test
    fun `generic leftovers become a plain Call title`() {
        assertThat(RecordingNames.parse("call_2026-11-26 10-20.3gp", dubai))
            .isEqualTo(RecordingNames.Parsed("Call", at(2026, 11, 26, 10, 20)))
        assertThat(RecordingNames.parse("REC_20261126_102030.m4a", dubai))
            .isEqualTo(RecordingNames.Parsed("Call", at(2026, 11, 26, 10, 20, 30)))
    }

    @Test
    fun `names without a timestamp keep a cleaned title`() {
        assertThat(RecordingNames.parse("PTT-voice_note.ogg", dubai))
            .isEqualTo(RecordingNames.Parsed("PTT-voice note", null))
        assertThat(RecordingNames.parse(".m4a", dubai).title).isEqualTo("Call")
    }

    @Test
    fun `impossible dates are ignored instead of crashing`() {
        assertThat(RecordingNames.parse("Bob_241399_999999.m4a", dubai).recordedAt).isNull()
    }
}
