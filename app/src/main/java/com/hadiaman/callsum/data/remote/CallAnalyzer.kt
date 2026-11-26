package com.hadiaman.callsum.data.remote

import com.hadiaman.callsum.domain.model.ActionItem
import com.hadiaman.callsum.domain.model.CallSummary
import com.hadiaman.callsum.domain.model.Sentiment
import com.hadiaman.callsum.domain.model.SummaryLanguages
import com.hadiaman.callsum.domain.model.TranscriptLine
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.Clock
import javax.inject.Inject

/** Turns uploaded call audio into a [CallSummary]. */
interface CallAnalyzer {
    suspend fun analyze(
        apiKey: String,
        model: String,
        fileUri: String,
        mimeType: String,
        summaryLanguage: String,
    ): CallSummary
}

class GeminiCallAnalyzer @Inject constructor(
    private val client: GeminiClient,
    private val json: Json,
    private val clock: Clock,
) : CallAnalyzer {

    override suspend fun analyze(
        apiKey: String,
        model: String,
        fileUri: String,
        mimeType: String,
        summaryLanguage: String,
    ): CallSummary {
        val request = CallPrompt.buildRequest(fileUri, mimeType, summaryLanguage)
        val response = client.generateContent(apiKey, model, request)
        val analysis = parse(answerText(response))
        return analysis.toDomain(model, summaryLanguage, clock.millis())
    }

    private fun answerText(response: GenerateContentResponse): String {
        response.promptFeedback?.blockReason?.let { throw GeminiException.Blocked(it) }
        val candidate = response.candidates.firstOrNull()
            ?: throw GeminiException.BadResponse("no candidates")
        when (candidate.finishReason) {
            "MAX_TOKENS" -> throw GeminiException.Truncated()
            in BLOCKING_FINISH_REASONS -> throw GeminiException.Blocked(candidate.finishReason.orEmpty())
        }
        val text = candidate.content?.parts.orEmpty()
            .filter { it.thought != true }
            .mapNotNull { it.text }
            .joinToString("")
        if (text.isBlank()) throw GeminiException.BadResponse("empty answer (${candidate.finishReason})")
        return text
    }

    private fun parse(text: String): CallAnalysisJson {
        // Structured output should be bare JSON; tolerate a Markdown code fence just in case.
        val body = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        return try {
            json.decodeFromString<CallAnalysisJson>(body)
        } catch (e: SerializationException) {
            throw GeminiException.BadResponse("malformed JSON", e)
        } catch (e: IllegalArgumentException) {
            throw GeminiException.BadResponse("malformed JSON", e)
        }
    }

    private companion object {
        val BLOCKING_FINISH_REASONS = setOf(
            "SAFETY", "RECITATION", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII", "LANGUAGE",
        )
    }
}

/** Wire format of the model's JSON answer (see [CallPrompt.RESPONSE_SCHEMA]). */
@Serializable
internal data class CallAnalysisJson(
    @SerialName("spoken_languages") val spokenLanguages: List<String> = emptyList(),
    val transcript: List<TranscriptLine> = emptyList(),
    val participants: List<String> = emptyList(),
    val title: String = "",
    val overview: String = "",
    @SerialName("key_points") val keyPoints: List<String> = emptyList(),
    @SerialName("action_items") val actionItems: List<ActionItem> = emptyList(),
    val sentiment: String = "neutral",
) {
    fun toDomain(model: String, requestedLanguage: String, createdAt: Long) = CallSummary(
        title = title.trim().ifEmpty { "Call summary" },
        overview = overview.trim(),
        keyPoints = keyPoints.map { it.trim() }.filter { it.isNotEmpty() },
        actionItems = actionItems
            .filter { it.task.isNotBlank() }
            .map { ActionItem(it.task.trim(), it.owner?.trim()?.ifEmpty { null }, it.due?.trim()?.ifEmpty { null }) },
        participants = participants.map { it.trim() }.filter { it.isNotEmpty() },
        spokenLanguages = spokenLanguages.map { it.trim() }.filter { it.isNotEmpty() },
        sentiment = Sentiment.entries.firstOrNull { it.name.equals(sentiment.trim(), ignoreCase = true) }
            ?: Sentiment.NEUTRAL,
        transcript = transcript
            .filter { it.text.isNotBlank() }
            .map { TranscriptLine(it.speaker.trim().ifEmpty { "Speaker" }, it.text.trim(), it.timestamp?.trim()) },
        model = model,
        summaryLanguage = if (requestedLanguage == SummaryLanguages.SAME_AS_CALL) {
            spokenLanguages.firstOrNull()?.trim() ?: requestedLanguage
        } else {
            requestedLanguage
        },
        createdAt = createdAt,
    )
}
