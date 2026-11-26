package com.hadiaman.callsum.data.local

import com.google.common.truth.Truth.assertThat
import com.hadiaman.callsum.domain.model.ActionItem
import com.hadiaman.callsum.domain.model.TranscriptLine
import org.junit.Test

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun `transcript round-trips and keeps non-latin scripts searchable`() {
        val transcript = listOf(
            TranscriptLine(speaker = "Speaker 1", text = "مرحبا، كيف حالك؟", timestamp = "00:03"),
            TranscriptLine(speaker = "Speaker 2", text = "സുഖമാണ്, നന്ദി"),
        )

        val json = converters.transcriptToJson(transcript)

        assertThat(converters.jsonToTranscript(json)).isEqualTo(transcript)
        // Stored as raw UTF-8 (not \u escapes) so SQL LIKE can match words in any language.
        assertThat(json).contains("كيف")
        assertThat(json).contains("നന്ദി")
    }

    @Test
    fun `action items keep optional fields`() {
        val items = listOf(ActionItem("Send the invoice", owner = "Hadi", due = "Friday"), ActionItem("Call back"))

        assertThat(converters.jsonToActionItems(converters.actionItemsToJson(items))).isEqualTo(items)
    }

    @Test
    fun `like escaping neutralises wildcards`() {
        assertThat("50%_off\\".escapeForLike()).isEqualTo("50\\%\\_off\\\\")
    }
}
