package com.hadiaman.callsum.data.remote

import com.hadiaman.callsum.domain.model.SummaryLanguages
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Prompt and response schema for analysing one call. One request returns transcript + summary. */
object CallPrompt {

    val SYSTEM_INSTRUCTION = """
        You analyse recorded phone calls for the person who recorded them.
        The audio can be in any language, including several languages mixed in one call
        (for example Arabic with English, Malayalam with English, or Hindi with English).

        Transcript rules:
        - Transcribe what is said in the original language(s), using each language's native script. Never translate the transcript.
        - Start a new entry at every change of speaker. Label speakers "Speaker 1", "Speaker 2", ... in order of first appearance.
          If a speaker's name is clearly said in the call, use that name instead, consistently.
        - Give each entry the mm:ss offset where it starts (h:mm:ss for calls longer than an hour).
        - Write [inaudible] for unclear audio instead of guessing.

        Summary rules:
        - Use only what is in the audio. Never invent names, numbers, dates or commitments.
        - Keep names, phone numbers, amounts, dates, addresses and reference numbers exactly as spoken.
        - title: at most 8 words.
        - overview: 2 to 4 sentences covering who spoke, why, and the outcome.
        - key_points: important facts and decisions, most important first, at most 8.
        - action_items: only concrete commitments or follow-ups; owner is who will do it, due is the deadline as stated.
        - participants: names, or roles when names are unknown (e.g. "Speaker 2 (bank agent)").
        - spoken_languages: English names of the languages heard, main language first.
        - sentiment: the overall tone of the call.
        - If there is no intelligible speech, say so in the overview and leave the lists empty.
    """.trimIndent()

    fun userInstruction(summaryLanguage: String): String {
        val languageRule = if (summaryLanguage == SummaryLanguages.SAME_AS_CALL) {
            "Write title, overview, key_points, action_items and participants in the main language spoken " +
                "in the call, in its native script."
        } else {
            "Write title, overview, key_points, action_items and participants in $summaryLanguage. " +
                "The transcript stays in the original language."
        }
        return "Analyse this call recording. $languageRule"
    }

    fun buildRequest(fileUri: String, mimeType: String, summaryLanguage: String) = GenerateContentRequest(
        systemInstruction = Content(parts = listOf(Part(text = SYSTEM_INSTRUCTION))),
        contents = listOf(
            Content(
                role = "user",
                parts = listOf(
                    Part(fileData = FileData(mimeType = mimeType, fileUri = fileUri)),
                    Part(text = userInstruction(summaryLanguage)),
                ),
            ),
        ),
        generationConfig = GenerationConfig(
            responseMimeType = "application/json",
            responseJsonSchema = RESPONSE_SCHEMA,
        ),
    )

    /**
     * JSON Schema for the answer. The transcript comes first on purpose: the model writes the
     * summary after it has "heard" the whole call, which produces more faithful summaries.
     */
    val RESPONSE_SCHEMA: JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            stringArray("spoken_languages", "Languages heard, main language first, as English names")
            putJsonObject("transcript") {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        string("speaker", "Speaker label or name")
                        string("timestamp", "Start offset, mm:ss")
                        string("text", "Verbatim speech in the original language and script")
                    }
                    putJsonArray("required") { add("speaker"); add("text") }
                }
            }
            stringArray("participants", "People on the call")
            string("title", "Headline of at most 8 words")
            string("overview", "2-4 sentence summary")
            stringArray("key_points", "Important facts and decisions")
            putJsonObject("action_items") {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        string("task", "What needs to be done")
                        string("owner", "Who will do it, if stated")
                        string("due", "Deadline as stated, if any")
                    }
                    putJsonArray("required") { add("task") }
                }
            }
            putJsonObject("sentiment") {
                put("type", "string")
                putJsonArray("enum") { listOf("positive", "neutral", "negative", "mixed").forEach { add(it) } }
            }
        }
        putJsonArray("required") {
            listOf(
                "spoken_languages", "transcript", "participants", "title",
                "overview", "key_points", "action_items", "sentiment",
            ).forEach { add(it) }
        }
    }

    private fun JsonObjectBuilder.string(name: String, description: String) = putJsonObject(name) {
        put("type", "string")
        put("description", description)
    }

    private fun JsonObjectBuilder.stringArray(name: String, description: String) = putJsonObject(name) {
        put("type", "array")
        put("description", description)
        putJsonObject("items") { put("type", "string") }
    }
}
