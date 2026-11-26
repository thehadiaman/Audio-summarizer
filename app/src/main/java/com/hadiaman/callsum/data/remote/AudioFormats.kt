package com.hadiaman.callsum.data.remote

/** Maps recorder output formats to the audio MIME types Gemini accepts. */
object AudioFormats {

    private val byMime = mapOf(
        "audio/wav" to "audio/wav", "audio/x-wav" to "audio/wav", "audio/wave" to "audio/wav",
        "audio/vnd.wave" to "audio/wav",
        "audio/mpeg" to "audio/mpeg", "audio/mp3" to "audio/mpeg", "audio/mpeg3" to "audio/mpeg",
        "audio/x-mp3" to "audio/mpeg",
        "audio/aac" to "audio/aac", "audio/x-aac" to "audio/aac", "audio/aacp" to "audio/aac",
        "audio/mp4" to "audio/m4a", "audio/m4a" to "audio/m4a", "audio/x-m4a" to "audio/m4a",
        "audio/ogg" to "audio/ogg", "application/ogg" to "audio/ogg", "audio/vorbis" to "audio/ogg",
        "audio/opus" to "audio/opus",
        "audio/flac" to "audio/flac", "audio/x-flac" to "audio/flac",
        "audio/aiff" to "audio/aiff", "audio/x-aiff" to "audio/aiff",
        "audio/webm" to "audio/webm",
    )

    private val byExtension = mapOf(
        "wav" to "audio/wav",
        "mp3" to "audio/mpeg",
        "aac" to "audio/aac",
        "m4a" to "audio/m4a", "mp4" to "audio/m4a",
        "ogg" to "audio/ogg", "oga" to "audio/ogg",
        "opus" to "audio/opus",
        "flac" to "audio/flac",
        "aif" to "audio/aiff", "aiff" to "audio/aiff",
        "webm" to "audio/webm",
    )

    /** Formats phones commonly record calls in that Gemini doesn't accept directly; they get converted to M4A. */
    private val convertible = setOf("amr", "3gp", "3gpp", "awb", "audio/amr", "audio/3gpp", "audio/amr-wb", "video/3gpp")

    /**
     * Returns the Gemini MIME type for this recording, or null when it must be converted first.
     * The file extension wins over a generic MIME type such as application/octet-stream.
     */
    fun geminiMimeType(mimeType: String?, fileName: String?): String? {
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        byExtension[ext]?.let { return it }
        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return byMime[mime]
    }

    fun needsConversion(mimeType: String?, fileName: String?): Boolean {
        if (geminiMimeType(mimeType, fileName) != null) return false
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return ext in convertible || mime in convertible
    }
}
