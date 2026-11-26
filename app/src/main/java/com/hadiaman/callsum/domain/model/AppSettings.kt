package com.hadiaman.callsum.domain.model

data class AppSettings(
    val hasApiKey: Boolean = false,
    val model: String = GeminiModels.DEFAULT,
    /** Language for the summary text; [SummaryLanguages.SAME_AS_CALL] keeps the call's own language. */
    val summaryLanguage: String = SummaryLanguages.DEFAULT,
    val autoSummarize: Boolean = true,
    /** Persisted SAF tree URI of the phone's call-recorder folder, if auto-import is enabled. */
    val watchedFolderUri: String? = null,
    /** When the folder was linked; only recordings newer than this are summarised automatically. */
    val watchedFolderSince: Long = 0,
    val dynamicColor: Boolean = false,
)

object GeminiModels {
    const val DEFAULT = "gemini-3.8-flash"

    /** Stable models that accept audio input. Any other model ID can be typed in Settings. */
    val SUGGESTED = listOf(
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash-lite",
    )
}

object SummaryLanguages {
    const val SAME_AS_CALL = "Same as call"
    const val DEFAULT = "English"

    val OPTIONS = listOf(
        SAME_AS_CALL, "English", "Arabic", "Hindi", "Urdu", "Malayalam", "Tamil", "Bengali",
        "Tagalog", "French", "Spanish", "German", "Russian", "Chinese", "Persian", "Turkish",
    )
}
