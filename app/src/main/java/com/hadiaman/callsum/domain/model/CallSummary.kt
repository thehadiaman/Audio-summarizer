package com.hadiaman.callsum.domain.model

import kotlinx.serialization.Serializable

/** Structured result of analysing one call. Text fields are written in [summaryLanguage]. */
data class CallSummary(
    val title: String,
    val overview: String,
    val keyPoints: List<String>,
    val actionItems: List<ActionItem>,
    val participants: List<String>,
    /** Languages spoken in the call, e.g. ["Arabic", "English"]. */
    val spokenLanguages: List<String>,
    val sentiment: Sentiment,
    /** Transcript in the original spoken language(s). */
    val transcript: List<TranscriptLine>,
    val model: String,
    val summaryLanguage: String,
    val createdAt: Long,
)

@Serializable
data class ActionItem(
    val task: String,
    val owner: String? = null,
    val due: String? = null,
)

@Serializable
data class TranscriptLine(
    val speaker: String,
    val text: String,
    /** Offset into the recording as "mm:ss", when the model provides one. */
    val timestamp: String? = null,
)

enum class Sentiment { POSITIVE, NEUTRAL, NEGATIVE, MIXED }
