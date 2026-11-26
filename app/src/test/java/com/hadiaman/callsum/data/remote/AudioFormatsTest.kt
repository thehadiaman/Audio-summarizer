package com.hadiaman.callsum.data.remote

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AudioFormatsTest {

    @Test
    fun `common call-recorder formats map to Gemini MIME types`() {
        assertThat(AudioFormats.geminiMimeType("audio/mp4", "Call with Ahmed.m4a")).isEqualTo("audio/m4a")
        assertThat(AudioFormats.geminiMimeType("audio/x-wav", "rec.wav")).isEqualTo("audio/wav")
        assertThat(AudioFormats.geminiMimeType("audio/mpeg", "call.mp3")).isEqualTo("audio/mpeg")
        assertThat(AudioFormats.geminiMimeType("audio/ogg; codecs=opus", "voice")).isEqualTo("audio/ogg")
    }

    @Test
    fun `extension wins over a generic MIME type`() {
        assertThat(AudioFormats.geminiMimeType("application/octet-stream", "call.aac")).isEqualTo("audio/aac")
    }

    @Test
    fun `AMR and 3GP recordings need conversion`() {
        assertThat(AudioFormats.geminiMimeType("audio/amr", "call.amr")).isNull()
        assertThat(AudioFormats.needsConversion("audio/amr", "call.amr")).isTrue()
        assertThat(AudioFormats.needsConversion("audio/3gpp", "call.3gp")).isTrue()
        assertThat(AudioFormats.needsConversion("audio/mp4", "call.m4a")).isFalse()
    }

    @Test
    fun `non-audio files are neither supported nor convertible`() {
        assertThat(AudioFormats.geminiMimeType("image/png", "photo.png")).isNull()
        assertThat(AudioFormats.needsConversion("image/png", "photo.png")).isFalse()
    }
}
